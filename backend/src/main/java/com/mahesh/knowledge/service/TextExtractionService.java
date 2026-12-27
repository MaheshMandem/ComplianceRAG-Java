package com.mahesh.knowledge.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class TextExtractionService {

    public record ExtractedPage(int pageNumber, String text) {}
    public record TextChunk(int chunkIndex, int pageNumber, String content, String sha256Digest) {}

    private final int chunkSize;
    private final int chunkOverlap;

    public TextExtractionService(
            @Value("${app.rag.chunk-size:650}") int chunkSize,
            @Value("${app.rag.chunk-overlap:120}") int chunkOverlap) {
        this.chunkSize = chunkSize;
        this.chunkOverlap = chunkOverlap;
    }

    public List<ExtractedPage> extractPages(String filename, InputStream stream) throws IOException {
        byte[] bytes = stream.readAllBytes();
        if (filename != null && filename.toLowerCase().endsWith(".pdf")) {
            try (PDDocument pdf = Loader.loadPDF(bytes)) {
                List<ExtractedPage> pages = new ArrayList<>();
                PDFTextStripper stripper = new PDFTextStripper();
                int total = pdf.getNumberOfPages();
                for (int p = 1; p <= total; p++) {
                    stripper.setStartPage(p);
                    stripper.setEndPage(p);
                    String text = stripper.getText(pdf).trim();
                    if (!text.isBlank()) {
                        pages.add(new ExtractedPage(p, text));
                    }
                }
                return pages;
            }
        }
        String plain = new String(bytes, StandardCharsets.UTF_8).trim();
        return plain.isBlank() ? List.of() : List.of(new ExtractedPage(1, plain));
    }

    public List<TextChunk> chunkPages(List<ExtractedPage> pages) {
        List<TextChunk> chunks = new ArrayList<>();
        int idx = 0;
        for (ExtractedPage page : pages) {
            String normalized = page.text().replaceAll("\\s+", " ").trim();
            if (normalized.isEmpty()) continue;

            int start = 0;
            while (start < normalized.length()) {
                int end = Math.min(normalized.length(), start + chunkSize);
                if (end < normalized.length()) {
                    int lastSpace = normalized.lastIndexOf(' ', end);
                    if (lastSpace > start + (chunkSize / 2)) {
                        end = lastSpace;
                    }
                }
                String slice = normalized.substring(start, end).trim();
                if (!slice.isEmpty()) {
                    chunks.add(new TextChunk(idx++, page.pageNumber(), slice, sha256(slice)));
                }
                if (end >= normalized.length()) break;
                start = Math.max(start + 1, end - chunkOverlap);
            }
        }
        return chunks;
    }

    public String sha256(String input) {
        return sha256Bytes(input.getBytes(StandardCharsets.UTF_8));
    }

    public String sha256Bytes(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(bytes));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
