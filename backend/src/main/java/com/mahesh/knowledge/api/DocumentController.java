package com.mahesh.knowledge.api;

import com.mahesh.knowledge.api.dto.KnowledgeDtos.ChunkDto;
import com.mahesh.knowledge.api.dto.KnowledgeDtos.DocumentSummary;
import com.mahesh.knowledge.api.dto.KnowledgeDtos.TextIngestionRequest;
import com.mahesh.knowledge.security.AuthenticatedUser;
import com.mahesh.knowledge.service.DocumentIngestionService;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    private final DocumentIngestionService ingestionService;

    public DocumentController(DocumentIngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentSummary uploadFile(
            @RequestPart("file") MultipartFile file,
            @RequestParam(value = "title", required = false) String title,
            @AuthenticationPrincipal AuthenticatedUser user) throws IOException {
        return ingestionService.ingestFile(file, title, user);
    }

    @PostMapping("/text")
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentSummary ingestText(
            @Valid @RequestBody TextIngestionRequest request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ingestionService.ingestText(request.title(), request.content(), user);
    }

    @GetMapping
    public List<DocumentSummary> list(@AuthenticationPrincipal AuthenticatedUser user) {
        return ingestionService.listDocuments(user);
    }

    @GetMapping("/{id}/chunks")
    public List<ChunkDto> chunks(
            @PathVariable UUID id,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ingestionService.listChunks(id, user);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @PathVariable UUID id,
            @AuthenticationPrincipal AuthenticatedUser user) {
        ingestionService.deleteDocument(id, user);
    }
}
