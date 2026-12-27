package com.mahesh.knowledge.service;

import com.mahesh.knowledge.domain.DocumentChunk;
import com.mahesh.knowledge.repository.DocumentChunkRepository;
import java.util.Comparator;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class VectorSearchService {

    public record ScoredChunk(DocumentChunk chunk, double score) {}

    private final DocumentChunkRepository chunkRepository;
    private final EmbeddingService embeddingService;
    private final int topK;
    private final double minSimilarity;

    public VectorSearchService(
            DocumentChunkRepository chunkRepository,
            EmbeddingService embeddingService,
            @Value("${app.rag.top-k:4}") int topK,
            @Value("${app.rag.min-similarity:0.12}") double minSimilarity) {
        this.chunkRepository = chunkRepository;
        this.embeddingService = embeddingService;
        this.topK = topK;
        this.minSimilarity = minSimilarity;
    }

    /**
     * Tenant-isolated similarity retrieval: chunks are strictly filtered by tenantId
     * before similarity ranking or LLM context assembly.
     */
    public List<ScoredChunk> search(String tenantId, String query) {
        double[] queryVec = embeddingService.embed(query);
        List<DocumentChunk> tenantChunks = chunkRepository.findAllWithDocumentByTenantId(tenantId);

        return tenantChunks.stream()
                .map(chunk -> {
                    double[] chunkVec = embeddingService.deserialize(chunk.getEmbeddingJson());
                    double sim = embeddingService.cosineSimilarity(queryVec, chunkVec);
                    return new ScoredChunk(chunk, sim);
                })
                .filter(sc -> sc.score() >= minSimilarity)
                .sorted(Comparator.comparingDouble(ScoredChunk::score).reversed())
                .limit(topK)
                .toList();
    }
}
