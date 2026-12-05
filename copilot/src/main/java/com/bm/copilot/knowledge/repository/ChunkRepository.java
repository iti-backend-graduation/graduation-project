package com.bm.copilot.knowledge.repository;

import com.bm.copilot.knowledge.model.Chunk;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface ChunkRepository extends JpaRepository<Chunk, UUID> {
    long countByDocumentId(UUID documentId);

    List<Chunk> findAllByDocumentIdOrderByChunkIndex(UUID documentId);

    @Modifying
    @Query("delete from Chunk chunk where chunk.document.id = :documentId")
    int deleteByDocumentId(@Param("documentId") UUID documentId);
}
