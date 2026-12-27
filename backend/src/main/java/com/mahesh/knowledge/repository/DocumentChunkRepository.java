package com.mahesh.knowledge.repository;

import com.mahesh.knowledge.domain.DocumentChunk;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DocumentChunkRepository extends JpaRepository<DocumentChunk, UUID> {
    @Query("SELECT c FROM DocumentChunk c JOIN FETCH c.document WHERE c.tenantId = :tenantId")
    List<DocumentChunk> findAllWithDocumentByTenantId(@Param("tenantId") String tenantId);

    List<DocumentChunk> findByDocumentIdAndTenantIdOrderByChunkIndexAsc(UUID documentId, String tenantId);
    void deleteByDocumentIdAndTenantId(UUID documentId, String tenantId);
}
