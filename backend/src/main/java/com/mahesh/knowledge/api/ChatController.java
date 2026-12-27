package com.mahesh.knowledge.api;

import com.mahesh.knowledge.api.dto.KnowledgeDtos.*;
import com.mahesh.knowledge.security.AuthenticatedUser;
import com.mahesh.knowledge.service.RagService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final RagService ragService;

    public ChatController(RagService ragService) {
        this.ragService = ragService;
    }

    @PostMapping("/ask")
    public AskResponse ask(
            @Valid @RequestBody AskRequest request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ragService.ask(request, user);
    }

    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(
            @Valid @RequestBody AskRequest request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ragService.streamAsk(request, user);
    }

    @GetMapping("/sessions")
    public List<SessionSummary> sessions(@AuthenticationPrincipal AuthenticatedUser user) {
        return ragService.listSessions(user);
    }

    @GetMapping("/sessions/{id}/messages")
    public List<MessageDto> messages(
            @PathVariable UUID id,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ragService.listMessages(id, user);
    }
}
