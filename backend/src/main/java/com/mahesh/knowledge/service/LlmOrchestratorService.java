package com.mahesh.knowledge.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mahesh.knowledge.api.dto.KnowledgeDtos.CitationDto;
import com.mahesh.knowledge.api.dto.KnowledgeDtos.ProviderStatusResponse;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class LlmOrchestratorService {

    public record GenerationResult(String answer, String providerUsed) {}

    private static final String GROUNDED_SYSTEM_RULE = """
            You are an Enterprise AI Knowledge Assistant.
            Answer ONLY using the supplied context blocks.
            Cite supporting facts inline using [1], [2], etc. matching the block numbers.
            If the answer cannot be verified from the context blocks, respond exactly:
            "Insufficient verified context in uploaded documents."
            """;

    private final String geminiApiKey;
    private final String geminiModel;
    private final String anthropicApiKey;
    private final String anthropicModel;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public LlmOrchestratorService(
            @Value("${app.llm.gemini-api-key:}") String geminiApiKey,
            @Value("${app.llm.gemini-model:gemini-2.0-flash}") String geminiModel,
            @Value("${app.llm.anthropic-api-key:}") String anthropicApiKey,
            @Value("${app.llm.anthropic-model:claude-3-5-sonnet-latest}") String anthropicModel,
            ObjectMapper objectMapper) {
        this.geminiApiKey = geminiApiKey == null ? "" : geminiApiKey.trim();
        this.geminiModel = geminiModel;
        this.anthropicApiKey = anthropicApiKey == null ? "" : anthropicApiKey.trim();
        this.anthropicModel = anthropicModel;
        this.objectMapper = objectMapper;
        this.restClient = RestClient.builder().build();
    }

    public ProviderStatusResponse getProviderStatus() {
        return new ProviderStatusResponse(
                !geminiApiKey.isEmpty(),
                !anthropicApiKey.isEmpty(),
                geminiApiKey.isEmpty() && anthropicApiKey.isEmpty()
                        ? "Grounded Extractive Synthesis (Local)"
                        : "Live LLM Provider Active"
        );
    }

    public GenerationResult generateGroundedAnswer(
            String question,
            List<CitationDto> citations,
            String requestedProvider) {

        if (citations.isEmpty()) {
            return new GenerationResult(
                    "Insufficient verified context in uploaded documents. Try uploading a relevant SOP, policy, or technical specification for your tenant.",
                    "GUARDRAIL_ABSTAIN"
            );
        }

        String contextPrompt = buildPrompt(question, citations);
        String provider = requestedProvider == null ? "AUTO" : requestedProvider.trim().toUpperCase();

        if (("GEMINI".equals(provider) || "AUTO".equals(provider)) && !geminiApiKey.isEmpty()) {
            try {
                return new GenerationResult(callGemini(contextPrompt), "GEMINI (" + geminiModel + ")");
            } catch (Exception ignored) {
                // Fall back gracefully if key/network is unavailable
            }
        }

        if (("CLAUDE".equals(provider) || "AUTO".equals(provider)) && !anthropicApiKey.isEmpty()) {
            try {
                return new GenerationResult(callClaude(contextPrompt), "CLAUDE (" + anthropicModel + ")");
            } catch (Exception ignored) {
                // Fall back gracefully
            }
        }

        return new GenerationResult(synthesizeGroundedAnswer(citations), "LOCAL_GROUNDED_SYNTHESIS");
    }

    private String buildPrompt(String question, List<CitationDto> citations) {
        String blocks = citations.stream()
                .map(c -> "[%d] Source: %s (Page %d, Chunk %d)\n%s".formatted(
                        c.index(), c.documentTitle(), c.pageNumber(), c.chunkIndex(), c.excerpt()))
                .collect(Collectors.joining("\n\n"));
        return "CONTEXT BLOCKS:\n" + blocks + "\n\nUSER QUESTION:\n" + question;
    }

    private String callGemini(String prompt) throws Exception {
        String url = "https://generativelanguage.googleapis.com/v1beta/models/"
                + geminiModel + ":generateContent?key=" + geminiApiKey;
        Map<String, Object> body = Map.of(
                "systemInstruction", Map.of("parts", List.of(Map.of("text", GROUNDED_SYSTEM_RULE))),
                "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt))))
        );
        String raw = restClient.post()
                .uri(url)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);
        JsonNode root = objectMapper.readTree(raw);
        return root.path("candidates").path(0).path("content").path("parts").path(0).path("text").asText();
    }

    private String callClaude(String prompt) throws Exception {
        Map<String, Object> body = Map.of(
                "model", anthropicModel,
                "max_tokens", 700,
                "system", GROUNDED_SYSTEM_RULE,
                "messages", List.of(Map.of("role", "user", "content", prompt))
        );
        String raw = restClient.post()
                .uri("https://api.anthropic.com/v1/messages")
                .header("x-api-key", anthropicApiKey)
                .header("anthropic-version", "2023-06-01")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);
        JsonNode root = objectMapper.readTree(raw);
        return root.path("content").path(0).path("text").asText();
    }

    private String synthesizeGroundedAnswer(List<CitationDto> citations) {
        StringBuilder sb = new StringBuilder();
        sb.append("Based on the verified documents in your tenant workspace:\n\n");
        for (CitationDto c : citations) {
            sb.append("- ").append(c.excerpt())
              .append(" [").append(c.index()).append("]\n");
        }
        sb.append("\nEvery statement above is directly cited from the retrieved source chunks.");
        return sb.toString();
    }
}
