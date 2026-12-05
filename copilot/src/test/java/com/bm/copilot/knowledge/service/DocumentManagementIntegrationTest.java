package com.bm.copilot.knowledge.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bm.copilot.TestcontainersConfiguration;
import com.bm.copilot.WorkflowTestTokens;
import com.bm.copilot.knowledge.pipeline.Embedder;
import com.bm.copilot.knowledge.repository.ChunkRepository;
import com.bm.copilot.knowledge.repository.DocumentRepository;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Primary;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, DocumentManagementIntegrationTest.FixedEmbedderConfiguration.class})
@Transactional
class DocumentManagementIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    IngestionService ingestionService;

    @Autowired
    DocumentRepository documentRepository;

    @Autowired
    ChunkRepository chunkRepository;

    private String supervisor;
    private String employee;

    @BeforeEach
    void tokens() throws Exception {
        supervisor = WorkflowTestTokens.supervisor1(mockMvc);
        employee = WorkflowTestTokens.employee1(mockMvc);
    }

    @Test
    void supervisorCanReindexAndDeleteAWholeDocumentVersion() throws Exception {
        IngestionResult ingested = ingestionService.ingest("management-fixture.md",
                "# Synthetic policy\nA card replacement costs a synthetic fee.".getBytes(StandardCharsets.UTF_8));
        UUID id = ingested.documentId();
        var oldChunkIds = chunkRepository.findAllByDocumentIdOrderByChunkIndex(id).stream()
                .map(chunk -> chunk.getId()).toList();
        float oldEmbeddingValue = chunkRepository.findAllByDocumentIdOrderByChunkIndex(id).get(0)
                .getEmbedding()[0];

        mockMvc.perform(post("/api/admin/documents/" + id + "/reindex").header("Authorization", supervisor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(2))
                .andExpect(jsonPath("$.chunkCount").value(ingested.chunkCount()));

        var reindexed = chunkRepository.findAllByDocumentIdOrderByChunkIndex(id);
        assertThat(reindexed).extracting(chunk -> chunk.getId()).containsExactlyElementsOf(oldChunkIds);
        assertThat(reindexed.get(0).getEmbedding()[0]).isNotEqualTo(oldEmbeddingValue);

        mockMvc.perform(delete("/api/admin/documents/" + id).header("Authorization", employee))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/admin/documents/" + id).header("Authorization", supervisor))
                .andExpect(status().isNoContent());
        assertThat(documentRepository.existsById(id)).isFalse();
        assertThat(chunkRepository.countByDocumentId(id)).isZero();
    }

    @Test
    void unsupportedAndCorruptDocumentsReturnClientErrorsWithoutChangingTheIndex() throws Exception {
        long documentsBefore = documentRepository.count();
        long chunksBefore = chunkRepository.count();
        MockMultipartFile unsupported = new MockMultipartFile("file", "bad.txt", "text/plain",
                "not supported".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/admin/documents").file(unsupported).header("Authorization", supervisor))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_DOCUMENT"));

        MockMultipartFile corruptPdf = new MockMultipartFile("file", "corrupt.pdf", "application/pdf",
                "%PDF-1.4\nnot a PDF body\n%%EOF".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/admin/documents").file(corruptPdf).header("Authorization", supervisor))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_DOCUMENT"));

        assertThat(documentRepository.count()).isEqualTo(documentsBefore);
        assertThat(chunkRepository.count()).isEqualTo(chunksBefore);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedEmbedderConfiguration {
        @Bean
        @Primary
        Embedder changingEmbedder() {
            AtomicInteger sequence = new AtomicInteger();
            return text -> {
                float[] vector = new float[768];
                vector[0] = sequence.incrementAndGet();
                return vector;
            };
        }
    }
}
