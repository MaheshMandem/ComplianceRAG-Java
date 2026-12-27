package com.mahesh.knowledge.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class EmbeddingService {

    private static final int LOCAL_DIMENSIONS = 128;

    private final String geminiApiKey;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public EmbeddingService(
            @Value("${app.llm.gemini-api-key:}") String geminiApiKey,
            ObjectMapper objectMapper) {
        this.geminiApiKey = geminiApiKey == null ? "" : geminiApiKey.trim();
        this.objectMapper = objectMapper;
        this.restClient = RestClient.builder().build();
    }

    public double[] embed(String text) {
        if (!geminiApiKey.isEmpty()) {
            try {
                return callGeminiEmbedding(text);
            } catch (Exception ignored) {
                // Fall back to deterministic local semantic vector if remote embedding call fails
            }
        }
        return localFeatureVector(text);
    }

    private double[] callGeminiEmbedding(String text) throws Exception {
        String url = "https://generativelanguage.googleapis.com/v1beta/models/text-embedding-004:embedContent?key=" + geminiApiKey;
        Map<String, Object> body = Map.of(
                "model", "models/text-embedding-004",
                "content", Map.of("parts", List.of(Map.of("text", text)))
        );
        String raw = restClient.post()
                .uri(url)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);
        JsonNode values = objectMapper.readTree(raw).path("embedding").path("values");
        double[] vector = new double[values.size()];
        for (int i = 0; i < values.size(); i++) {
            vector[i] = values.get(i).asDouble();
        }
        return normalize(vector);
    }

    /**
     * Deterministic token + character-trigram hashed feature projection.
     * Ensures semantic retrieval & unit tests run offline without external API keys.
     */
    public double[] localFeatureVector(String text) {
        double[] vec = new double[LOCAL_DIMENSIONS];
        if (text == null || text.isBlank()) return vec;

        String cleaned = text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\s]", " ");
        String[] tokens = cleaned.trim().split("\\s+");
        for (String token : tokens) {
            if (token.length() < 2) continue;
            addHashedFeature(vec, "w:" + token, 1.0);
            if (token.length() >= 3) {
                for (int i = 0; i <= token.length() - 3; i++) {
                    addHashedFeature(vec, "g:" + token.substring(i, i + 3), 0.35);
                }
            }
        }
        return normalize(vec);
    }

    private void addHashedFeature(double[] vec, String feature, double weight) {
        byte[] bytes = feature.getBytes(StandardCharsets.UTF_8);
        int h = 0x811c9dc5;
        for (byte b : bytes) {
            h ^= (b & 0xff);
            h *= 0x01000193;
        }
        int idx = Math.floorMod(h, vec.length);
        double sign = ((h >>> 31) == 0) ? 1.0 : -1.0;
        vec[idx] += sign * weight;
    }

    public double cosineSimilarity(double[] a, double[] b) {
        if (a.length == 0 || b.length == 0 || a.length != b.length) return 0.0;
        double dot = 0.0;
        double normA = 0.0;
        double normB = 0.0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        if (normA == 0.0 || normB == 0.0) return 0.0;
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    public String serialize(double[] vector) {
        try {
            return objectMapper.writeValueAsString(vector);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize embedding", e);
        }
    }

    public double[] deserialize(String json) {
        try {
            return objectMapper.readValue(json, double[].class);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to deserialize embedding", e);
        }
    }

    private double[] normalize(double[] v) {
        double sumSq = 0.0;
        for (double x : v) sumSq += x * x;
        double norm = Math.sqrt(sumSq);
        if (norm == 0.0) return v;
        double[] out = new double[v.length];
        for (int i = 0; i < v.length; i++) out[i] = v[i] / norm;
        return out;
    }
}
