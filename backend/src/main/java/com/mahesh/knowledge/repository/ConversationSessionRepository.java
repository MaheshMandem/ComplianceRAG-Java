package com.mahesh.knowledge.repository;

import com.mahesh.knowledge.domain.ConversationSession;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConversationSessionRepository extends JpaRepository<ConversationSession, UUID> {
    List<ConversationSession> findByTenantIdAndUsernameOrderByUpdatedAtDesc(String tenantId, String username);
    Optional<ConversationSession> findByIdAndTenantIdAndUsername(UUID id, String tenantId, String username);
}
