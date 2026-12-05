package com.bm.copilot.knowledge.service;

import com.bm.copilot.common.NotFoundException;
import com.bm.copilot.knowledge.model.Document;
import com.bm.copilot.knowledge.pipeline.Embedder;
import com.bm.copilot.knowledge.pipeline.Indexer;
import com.bm.copilot.knowledge.repository.ChunkRepository;
import com.bm.copilot.knowledge.repository.DocumentRepository;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Supervisor operations on indexed document versions. */
@Service
public class DocumentManagementService {

    private final DocumentRepository documents;
    private final ChunkRepository chunks;
    private final Indexer indexer;
    private final Embedder embedder;

    public DocumentManagementService(DocumentRepository documents, ChunkRepository chunks,
                                     Indexer indexer, Embedder embedder) {
        this.documents = documents;
        this.chunks = chunks;
        this.indexer = indexer;
        this.embedder = embedder;
    }

    @Transactional
    public Document reindex(UUID id) {
        Document document = find(id);
        indexer.reindex(chunks.findAllByDocumentIdOrderByChunkIndex(id), embedder);
        document.markReindexed(OffsetDateTime.now());
        return document;
    }

    @Transactional
    public void delete(UUID id) {
        Document document = find(id);
        chunks.deleteAll(chunks.findAllByDocumentIdOrderByChunkIndex(id));
        documents.delete(document);
    }

    private Document find(UUID id) {
        return documents.findById(id).orElseThrow(() -> new NotFoundException("Document not found"));
    }
}
