package com.bm.copilot.knowledge.pipeline;

import com.bm.copilot.audit.AiUsageCommand;
import com.bm.copilot.audit.AiUsageService;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Embeds text with the configured Spring AI embedding model and records each call in the AI usage report
 * (step EMBEDDING), for both ingestion and question retrieval. A failure to record never fails the embedding.
 */
@Component
public class SpringAiEmbedder implements Embedder {

    static final String STEP = "EMBEDDING";

    private static final Logger log = LoggerFactory.getLogger(SpringAiEmbedder.class);

    private final ObjectProvider<EmbeddingModel> embeddingModels;
    private final AiUsageService aiUsageService;
    private final String configuredModel;

    public SpringAiEmbedder(ObjectProvider<EmbeddingModel> embeddingModels, AiUsageService aiUsageService,
                            @Value("${spring.ai.google.genai.embedding.text.model:embedding-model}") String configuredModel) {
        this.embeddingModels = embeddingModels;
        this.aiUsageService = aiUsageService;
        this.configuredModel = configuredModel;
    }

    @Override
    public float[] embed(String text) {
        // embedForResponse sends the same request as embed(String), but also returns the usage metadata.
        EmbeddingResponse response = embeddingModels.getObject().embedForResponse(List.of(text));
        recordUsage(response);
        return response.getResult().getOutput();
    }

    private void recordUsage(EmbeddingResponse response) {
        try {
            String model = response.getMetadata() == null ? null : response.getMetadata().getModel();
            Usage usage = response.getMetadata() == null ? null : response.getMetadata().getUsage();
            int promptTokens = usage == null || usage.getPromptTokens() == null ? 0 : usage.getPromptTokens();
            aiUsageService.record(new AiUsageCommand(STEP,
                    model == null || model.isBlank() ? configuredModel : model, promptTokens, 0));
        } catch (RuntimeException e) {
            log.error("Could not record AI usage for step {}", STEP, e);
        }
    }
}
