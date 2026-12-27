package com.mahesh.knowledge.service;

import com.mahesh.knowledge.api.dto.KnowledgeDtos.ChunkDto;
import com.mahesh.knowledge.api.dto.KnowledgeDtos.DocumentSummary;
import com.mahesh.knowledge.domain.DocumentChunk;
import com.mahesh.knowledge.domain.KnowledgeDocument;
import com.mahesh.knowledge.repository.DocumentChunkRepository;
import com.mahesh.knowledge.repository.KnowledgeDocumentRepository;
import com.mahesh.knowledge.security.AuthenticatedUser;
import com.mahesh.knowledge.service.TextExtractionService.ExtractedPage;
import com.mahesh.knowledge.service.TextExtractionService.TextChunk;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DocumentIngestionService {

    private final KnowledgeDocumentRepository documentRepository;
    private final DocumentChunkRepository chunkRepository;
    private final TextExtractionService extractionService;
    private final EmbeddingService embeddingService;

    public DocumentIngestionService(
            KnowledgeDocumentRepository documentRepository,
            DocumentChunkRepository chunkRepository,
            TextExtractionService extractionService,
            EmbeddingService embeddingService) {
        this.documentRepository = documentRepository;
        this.chunkRepository = chunkRepository;
        this.extractionService = extractionService;
        this.embeddingService = embeddingService;
    }

    @Transactional
    public DocumentSummary ingestFile(MultipartFile file, String titleOverride, AuthenticatedUser user) throws IOException {
        if (file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Uploaded file is empty");
        }
        String filename = file.getOriginalFilename() == null ? "document.txt" : file.getOriginalFilename();
        String title = (titleOverride != null && !titleOverride.isBlank()) ? titleOverride.trim() : filename;
        byte[] bytes = file.getBytes();
        String digest = extractionService.sha256Bytes(bytes);

        if (documentRepository.existsByTenantIdAndSha256Digest(user.tenantId(), digest)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Document with identical content already indexed for tenant");
        }

        List<ExtractedPage> pages = extractionService.extractPages(filename, new ByteArrayInputStream(bytes));
        return persistDocument(title, filename, digest, pages, user);
    }

    @Transactional
    public DocumentSummary ingestText(String title, String content, AuthenticatedUser user) {
        String digest = extractionService.sha256(content);
        if (documentRepository.existsByTenantIdAndSha256Digest(user.tenantId(), digest)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Document with identical content already indexed for tenant");
        }
        List<ExtractedPage> pages = List.of(new ExtractedPage(1, content.trim()));
        String filename = title.toLowerCase().replaceAll("[^a-z0-9]+", "-") + ".md";
        return persistDocument(title.trim(), filename, digest, pages, user);
    }

    private DocumentSummary persistDocument(
            String title,
            String filename,
            String digest,
            List<ExtractedPage> pages,
            AuthenticatedUser user) {
        List<TextChunk> chunks = extractionService.chunkPages(pages);
        if (chunks.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No extractable text found in document");
        }

        KnowledgeDocument doc = new KnowledgeDocument();
        doc.setTitle(title);
        doc.setFilename(filename);
        doc.setTenantId(user.tenantId());
        doc.setSha256Digest(digest);
        doc.setChunkCount(chunks.size());
        doc.setUploadedBy(user.username());
        doc = documentRepository.save(doc);

        List<DocumentChunk> entities = new ArrayList<>();
        for (TextChunk tc : chunks) {
            DocumentChunk entity = new DocumentChunk();
            entity.setDocument(doc);
            entity.setTenantId(user.tenantId());
            entity.setChunkIndex(tc.chunkIndex());
            entity.setPageNumber(tc.pageNumber());
            entity.setContent(tc.content());
            entity.setSha256Digest(tc.sha256Digest());
            entity.setEmbeddingJson(embeddingService.serialize(embeddingService.embed(tc.content())));
            entities.add(entity);
        }
        chunkRepository.saveAll(entities);
        return toSummary(doc);
    }

    @Transactional(readOnly = true)
    public List<DocumentSummary> listDocuments(AuthenticatedUser user) {
        return documentRepository.findByTenantIdOrderByCreatedAtDesc(user.tenantId())
                .stream()
                .map(this::toSummary)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ChunkDto> listChunks(UUID documentId, AuthenticatedUser user) {
        documentRepository.findByIdAndTenantId(documentId, user.tenantId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found for tenant"));
        return chunkRepository.findByDocumentIdAndTenantIdOrderByChunkIndexAsc(documentId, user.tenantId())
                .stream()
                .map(c -> new ChunkDto(c.getId(), c.getChunkIndex(), c.getPageNumber(), c.getContent(), c.getSha256Digest()))
                .toList();
    }

    @Transactional
    public void deleteDocument(UUID documentId, AuthenticatedUser user) {
        KnowledgeDocument doc = documentRepository.findByIdAndTenantId(documentId, user.tenantId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found for tenant"));
        chunkRepository.deleteByDocumentIdAndTenantId(documentId, user.tenantId());
        documentRepository.delete(doc);
    }

    private DocumentSummary toSummary(KnowledgeDocument doc) {
        return new DocumentSummary(
                doc.getId(),
                doc.getTitle(),
                doc.getFilename(),
                doc.getTenantId(),
                doc.getChunkCount(),
                doc.getUploadedBy(),
                doc.getCreatedAt()
        );
    }
}
