package com.bm.copilot.copilot.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.bm.copilot.copilot.AskResponse;
import com.bm.copilot.copilot.CopilotService;
import com.bm.copilot.knowledge.policy.ValidationResult;
import com.bm.copilot.retrieval.Citation;
import com.bm.copilot.retrieval.RetrievedChunk;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** A step that runs past its timeout is interrupted, and the fallback flow has the same timeout. */
class CopilotOrchestratorTimeoutTest {

    private static final Citation FEES = new Citation("16-synthetic-fee-schedule.pdf", 2, "Card fees");
    private static final RetrievedChunk FEE_CHUNK =
            new RetrievedChunk(UUID.randomUUID(), "The card replacement fee is 100 EGP.", FEES, 0.03);
    private static final AskResponse FEE_ANSWER =
            new AskResponse("The fee is 100 EGP.", List.of(FEES), false, false, null, null);

    private final RetrievalAgent retrievalAgent = mock(RetrievalAgent.class);
    private final PolicyCheckAgent policyCheckAgent = mock(PolicyCheckAgent.class);
    private final RequestPreparationAgent requestPreparationAgent = mock(RequestPreparationAgent.class);
    private final CopilotService copilotService = mock(CopilotService.class);
    private final CopilotOrchestrator orchestrator = new CopilotOrchestrator(retrievalAgent, policyCheckAgent,
            requestPreparationAgent, copilotService, Duration.ofMillis(300));

    @Test
    void aTimedOutStepIsInterruptedInsteadOfRunningOn() throws Exception {
        CountDownLatch interrupted = new CountDownLatch(1);
        AtomicInteger answerCalls = new AtomicInteger();
        when(retrievalAgent.run(any())).thenReturn(List.of(FEE_CHUNK));
        when(copilotService.answer(anyString(), anyList())).thenAnswer(invocation -> {
            if (answerCalls.incrementAndGet() == 1) {
                try {
                    Thread.sleep(5_000);
                } catch (InterruptedException e) {
                    interrupted.countDown();
                    throw e;
                }
            }
            return FEE_ANSWER;
        });
        when(copilotService.retrieve(anyString())).thenReturn(List.of(FEE_CHUNK));
        when(policyCheckAgent.run(any())).thenReturn(new ValidationResult(true, List.of(), List.of()));

        AskResponse response = orchestrator.ask("How much is a card replacement?");

        assertThat(response).isEqualTo(FEE_ANSWER);
        assertThat(interrupted.await(2, TimeUnit.SECONDS)).as("the slow step was interrupted").isTrue();
    }

    @Test
    void aSlowFallbackIsStoppedByTheStepTimeout() {
        when(retrievalAgent.run(any())).thenThrow(new IllegalStateException("retrieval unavailable"));
        when(copilotService.retrieve(anyString())).thenAnswer(invocation -> {
            Thread.sleep(5_000);
            return List.of(FEE_CHUNK);
        });

        long start = System.nanoTime();
        assertThatThrownBy(() -> orchestrator.ask("How much is a card replacement?"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("fallback-retrieval timed out");
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        assertThat(elapsedMs).isLessThan(2_000);
    }
}
