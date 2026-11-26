package com.kit.incident.knowledge;

import com.kit.incident.domain.enums.KnowledgeSourceType;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Component
public class DocumentTextExtractor {

    private static final long MAX_BYTES = 5L * 1024 * 1024;

    public KnowledgeSourceType resolveType(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Uploaded file is empty");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File exceeds 5 MB limit");
        }
        String name = file.getOriginalFilename() != null ? file.getOriginalFilename().toLowerCase(Locale.ROOT) : "";
        if (name.endsWith(".md")) {
            return KnowledgeSourceType.MARKDOWN;
        }
        if (name.endsWith(".txt")) {
            return KnowledgeSourceType.TEXT;
        }
        if (name.endsWith(".pdf")) {
            return KnowledgeSourceType.PDF;
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only .md, .txt, and .pdf files are supported");
    }

    public String extractText(MultipartFile file, KnowledgeSourceType type) {
        try {
            byte[] bytes = file.getBytes();
            if (type == KnowledgeSourceType.PDF) {
                try (PDDocument doc = Loader.loadPDF(bytes)) {
                    String text = new PDFTextStripper().getText(doc);
                    return normalize(text);
                }
            }
            return normalize(new String(bytes, StandardCharsets.UTF_8));
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Failed to read uploaded file: " + ex.getMessage());
        }
    }

    private String normalize(String text) {
        if (text == null || text.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Document contains no extractable text");
        }
        return text.trim();
    }
}
