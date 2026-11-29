package com.bm.copilot.copilot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.bm.copilot.audit.AiUsageService;
import com.bm.copilot.retrieval.Citation;
import com.bm.copilot.retrieval.RetrievalService;
import com.bm.copilot.retrieval.RetrievedChunk;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;

/** Recording usage can never cost the employee an answer, and quotes in documents reach the model unchanged. */
class CopilotServiceRobustnessTest {

    private final RetrievalService retrievalService = mock(RetrievalService.class);
    private final ChatModel chatModel = mock(ChatModel.class);
    private final AiUsageService aiUsageService = mock(AiUsageService.class);
    private final CopilotService service =
            new CopilotService(retrievalService, ChatClient.builder(chatModel), aiUsageService);

    private final RetrievedChunk feeChunk = new RetrievedChunk(UUID.randomUUID(),
            "The card replacement fee is 100 EGP.", new Citation("16-synthetic-fee-schedule.pdf", 2, "Card fees"), 0.03);

    @Test
    void aFailingUsageRecordDoesNotLoseTheAnswer() {
        when(retrievalService.search(anyString(), anyInt())).thenReturn(List.of(feeChunk));
        modelReplies("""
                {"answer":"100 EGP [1]","citedSourceIds":[1],"refused":false,"suggestServiceRequest":false}
                """);
        doThrow(new IllegalStateException("database down")).when(aiUsageService).record(any());

        AskResponse response = service.ask("How much is a card replacement?");

        assertThat(response.refused()).isFalse();
        assertThat(response.answer()).isEqualTo("100 EGP [1]");
    }

    @Test
    void quotesInDocumentTextAreEncodedNotReplaced() {
        RetrievedChunk quoted = new RetrievedChunk(UUID.randomUUID(), "Write \"LOST\" on the form.",
                new Citation("02-lost-stolen-card-procedure.md", null, "Steps"), 0.01);

        String message = CopilotService.buildUserMessage("What do I write on the form?", List.of(quoted));

        assertThat(message).contains("Write &quot;LOST&quot; on the form.");
    }

    private void modelReplies(String json) {
        ChatResponseMetadata metadata = ChatResponseMetadata.builder()
                .model("test-model")
                .usage(new DefaultUsage(120, 30))
                .build();
        ChatResponse response = new ChatResponse(List.of(new Generation(new AssistantMessage(json))), metadata);
        when(chatModel.getOptions()).thenReturn(ChatOptions.builder().build());
        when(chatModel.call(any(Prompt.class))).thenReturn(response);
    }
}
