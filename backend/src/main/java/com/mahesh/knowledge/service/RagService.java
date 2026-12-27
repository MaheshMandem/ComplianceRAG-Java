package com.mahesh.knowledge.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mahesh.knowledge.api.dto.KnowledgeDtos.*;
import com.mahesh.knowledge.domain.ConversationMessage;
import com.mahesh.knowledge.domain.ConversationSession;
import com.mahesh.knowledge.repository.ConversationMessageRepository;
import com.mahesh.knowledge.repository.ConversationSessionRepository;
import com.mahesh.knowledge.security.AuthenticatedUser;
import com.mahesh.knowledge.service.LlmOrchestratorService.GenerationResult;
import com.mahesh.knowledge.service.VectorSearchService.ScoredChunk;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Service
public class RagService {

    private final VectorSearchService vectorSearchService;
    private final LlmOrchestratorService llmOrchestratorService;
    private final ConversationSessionRepository sessionRepository;
    private final ConversationMessageRepository messageRepository;
    private final ObjectMapper objectMapper;

    public RagService(
            VectorSearchService vectorSearchService,
            LlmOrchestratorService llmOrchestratorService,
            ConversationSessionRepository sessionRepository,
            ConversationMessageRepository messageRepository,
            ObjectMapper objectMapper) {
        this.vectorSearchService = vectorSearchService;
        this.llmOrchestratorService = llmOrchestratorService;
        this.sessionRepository = sessionRepository;
        this.messageRepository = messageRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public AskResponse ask(AskRequest request, AuthenticatedUser user) {
        ConversationSession session = resolveOrCreateSession(request.sessionId(), request.question(), user);

        ConversationMessage userMsg = new ConversationMessage();
        userMsg.setSession(session);
        userMsg.setRole("USER");
        userMsg.setContent(request.question().trim());
        messageRepository.save(userMsg);

        List<ScoredChunk> hits = vectorSearchService.search(user.tenantId(), request.question());
        List<CitationDto> citations = toCitations(hits);

        GenerationResult gen = llmOrchestratorService.generateGroundedAnswer(
                request.question(), citations, request.provider());

        ConversationMessage assistantMsg = new ConversationMessage();
        assistantMsg.setSession(session);
        assistantMsg.setRole("ASSISTANT");
        assistantMsg.setContent(gen.answer());
        assistantMsg.setProviderUsed(gen.providerUsed());
        assistantMsg.setCitationsJson(serializeCitations(citations));
        messageRepository.save(assistantMsg);

        session.setUpdatedAt(Instant.now());
        sessionRepository.save(session);

        return new AskResponse(
                session.getId(),
                gen.answer(),
                gen.providerUsed(),
                !citations.isEmpty(),
                citations
        );
    }

    public SseEmitter streamAsk(AskRequest request, AuthenticatedUser user) {
        SseEmitter emitter = new SseEmitter(60_000L);
        CompletableFuture.runAsync(() -> {
            try {
                AskResponse response = ask(request, user);
                emitter.send(SseEmitter.event().name("citations").data(response.citations()));
                String[] words = response.answer().split("(?<=\\s)");
                for (String token : words) {
                    emitter.send(SseEmitter.event().name("token").data(token));
                    Thread.sleep(12);
                }
                emitter.send(SseEmitter.event().name("done").data(response));
                emitter.complete();
            } catch (Exception ex) {
                emitter.completeWithError(ex);
            }
        });
        return emitter;
    }

    @Transactional(readOnly = true)
    public List<SessionSummary> listSessions(AuthenticatedUser user) {
        return sessionRepository.findByTenantIdAndUsernameOrderByUpdatedAtDesc(user.tenantId(), user.username())
                .stream()
                .map(s -> new SessionSummary(s.getId(), s.getTitle(), s.getUpdatedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MessageDto> listMessages(UUID sessionId, AuthenticatedUser user) {
        sessionRepository.findByIdAndTenantIdAndUsername(sessionId, user.tenantId(), user.username())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Session not found"));
        return messageRepository.findBySessionIdOrderByCreatedAtAsc(sessionId)
                .stream()
                .map(m -> new MessageDto(
                        m.getId(),
                        m.getRole(),
                        m.getContent(),
                        m.getProviderUsed(),
                        deserializeCitations(m.getCitationsJson()),
                        m.getCreatedAt()
                ))
                .toList();
    }

    private ConversationSession resolveOrCreateSession(UUID sessionId, String question, AuthenticatedUser user) {
        if (sessionId != null) {
            return sessionRepository.findByIdAndTenantIdAndUsername(sessionId, user.tenantId(), user.username())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Session not found"));
        }
        ConversationSession session = new ConversationSession();
        session.setTenantId(user.tenantId());
        session.setUsername(user.username());
        String clean = question.trim();
        session.setTitle(clean.length() > 54 ? clean.substring(0, 54) + "..." : clean);
        return sessionRepository.save(session);
    }

    private List<CitationDto> toCitations(List<ScoredChunk> hits) {
        List<CitationDto> citations = new ArrayList<>();
        for (int i = 0; i < hits.size(); i++) {
            ScoredChunk sc = hits.get(i);
            var chunk = sc.chunk();
            citations.add(new CitationDto(
                    i + 1,
                    chunk.getDocument().getId(),
                    chunk.getDocument().getTitle(),
                    chunk.getPageNumber(),
                    chunk.getChunkIndex(),
                    Math.round(sc.score() * 1000.0) / 1000.0,
                    chunk.getContent()
            ));
        }
        return citations;
    }

    private String serializeCitations(List<CitationDto> citations) {
        try {
            return objectMapper.writeValueAsString(citations);
        } catch (Exception e) {
            return "[]";
        }
    }

    private List<CitationDto> deserializeCitations(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return List.of();
        }
    }
}
