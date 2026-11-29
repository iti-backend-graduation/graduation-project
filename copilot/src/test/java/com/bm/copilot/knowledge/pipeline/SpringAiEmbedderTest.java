package com.bm.copilot.knowledge.pipeline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bm.copilot.audit.AiUsageCommand;
import com.bm.copilot.audit.AiUsageService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.embedding.EmbeddingResponseMetadata;
import org.springframework.beans.factory.ObjectProvider;

/** Every embedding call is counted in the AI usage report, and a failing report never breaks the embedding. */
class SpringAiEmbedderTest {

    private static final float[] VECTOR = {0.1f, 0.2f, 0.3f};

    private final EmbeddingModel model = mock(EmbeddingModel.class);
    private final AiUsageService aiUsageService = mock(AiUsageService.class);
    private SpringAiEmbedder embedder;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        ObjectProvider<EmbeddingModel> models = mock(ObjectProvider.class);
        when(models.getObject()).thenReturn(model);
        embedder = new SpringAiEmbedder(models, aiUsageService, "gemini-embedding-001");
    }

    @Test
    void returnsTheVectorAndRecordsTheReportedUsage() {
        when(model.embedForResponse(List.of("card fee"))).thenReturn(response("provider-model", new DefaultUsage(7, 0)));

        float[] vector = embedder.embed("card fee");

        assertThat(vector).containsExactly(VECTOR);
        verify(aiUsageService).record(new AiUsageCommand("EMBEDDING", "provider-model", 7, 0));
    }

    @Test
    void usesTheConfiguredModelNameWhenTheProviderReportsNone() {
        when(model.embedForResponse(List.of("card fee"))).thenReturn(response(null, null));

        embedder.embed("card fee");

        verify(aiUsageService).record(new AiUsageCommand("EMBEDDING", "gemini-embedding-001", 0, 0));
    }

    @Test
    void aFailingUsageRecordDoesNotBreakTheEmbedding() {
        when(model.embedForResponse(List.of("card fee"))).thenReturn(response("provider-model", new DefaultUsage(7, 0)));
        doThrow(new IllegalStateException("database down")).when(aiUsageService).record(any());

        assertThat(embedder.embed("card fee")).containsExactly(VECTOR);
    }

    private static EmbeddingResponse response(String modelName, DefaultUsage usage) {
        return new EmbeddingResponse(List.of(new Embedding(VECTOR, 0)), new EmbeddingResponseMetadata(modelName, usage));
    }
}
