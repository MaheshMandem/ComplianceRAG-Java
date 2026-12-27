package com.mahesh.knowledge.repository;

import com.mahesh.knowledge.domain.ConversationMessage;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConversationMessageRepository extends JpaRepository<ConversationMessage, UUID> {
    List<ConversationMessage> findBySessionIdOrderByCreatedAtAsc(UUID sessionId);
}
