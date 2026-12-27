package com.mahesh.knowledge.repository;

import com.mahesh.knowledge.domain.KnowledgeDocument;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface KnowledgeDocumentRepository extends JpaRepository<KnowledgeDocument, UUID> {
    List<KnowledgeDocument> findByTenantIdOrderByCreatedAtDesc(String tenantId);
    Optional<KnowledgeDocument> findByIdAndTenantId(UUID id, String tenantId);
    boolean existsByTenantIdAndSha256Digest(String tenantId, String sha256Digest);
}
