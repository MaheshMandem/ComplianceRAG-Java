package com.mahesh.knowledge.api.dto;

import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class KnowledgeDtos {
    private KnowledgeDtos() {}

    public record LoginRequest(@NotBlank String username, @NotBlank String password) {}

    public record AuthResponse(
            String token,
            String username,
            String displayName,
            String tenantId,
            String role
    ) {}

    public record TextIngestionRequest(
            @NotBlank String title,
            @NotBlank String content
    ) {}

    public record DocumentSummary(
            UUID id,
            String title,
            String filename,
            String tenantId,
            int chunkCount,
            String uploadedBy,
            Instant createdAt
    ) {}

    public record ChunkDto(
            UUID id,
            int chunkIndex,
            int pageNumber,
            String content,
            String sha256Digest
    ) {}

    public record CitationDto(
            int index,
            UUID documentId,
            String documentTitle,
            int pageNumber,
            int chunkIndex,
            double similarityScore,
            String excerpt
    ) {}

    public record AskRequest(
            UUID sessionId,
            @NotBlank String question,
            String provider // AUTO, GEMINI, CLAUDE
    ) {}

    public record AskResponse(
            UUID sessionId,
            String answer,
            String providerUsed,
            boolean grounded,
            List<CitationDto> citations
    ) {}

    public record SessionSummary(
            UUID id,
            String title,
            Instant updatedAt
    ) {}

    public record MessageDto(
            UUID id,
            String role,
            String content,
            String providerUsed,
            List<CitationDto> citations,
            Instant createdAt
    ) {}

    public record ProviderStatusResponse(
            boolean geminiConfigured,
            boolean claudeConfigured,
            String activeFallbackMode
    ) {}
}
