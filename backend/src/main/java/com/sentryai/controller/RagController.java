package com.sentryai.controller;

import com.sentryai.rag.DocumentIngestionService;
import com.sentryai.rag.IngestionResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/**
 * RAG Document Controller.
 *
 * POST   /api/rag/upload           — upload and ingest document
 * POST   /api/rag/upload/batch     — upload multiple documents
 * DELETE /api/rag/documents/{docId} — remove document from vector store
 */
@Slf4j
@RestController
@RequestMapping("/api/rag")
@RequiredArgsConstructor
public class RagController {

    private final DocumentIngestionService ingestionService;
    private final com.sentryai.repository.RagDocumentRepository documentRepo;
    private final com.sentryai.repository.UserRepository userRepo;

    private static final List<String> ALLOWED_TYPES = List.of(
            "application/pdf",
            "text/plain",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/msword",
            "text/html",
            "text/markdown",
            "image/png",
            "image/jpeg",
            "image/gif",
            "image/webp"
    );
    
    @GetMapping("/documents")
    public ResponseEntity<List<com.sentryai.model.RagDocument>> listDocuments(
            @AuthenticationPrincipal UserDetails principal) {
        
        return userRepo.findByEmail(principal.getUsername())
                .map(u -> ResponseEntity.ok(documentRepo.findByUserIdOrderByCreatedAtDesc(u.getId())))
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/upload")
    public ResponseEntity<IngestionResult> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "sessionId", required = false) String sessionId,
            @AuthenticationPrincipal UserDetails principal) throws IOException {

        validateFile(file);
        String userId = principal.getUsername();
        log.info("[RAG] Upload: file={}, user={}", file.getOriginalFilename(), userId);

        IngestionResult result = ingestionService.ingest(file, userId, sessionId);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/upload/batch")
    public ResponseEntity<List<IngestionResult>> uploadBatch(
            @RequestParam("files") List<MultipartFile> files,
            @RequestParam(value = "sessionId", required = false) String sessionId,
            @AuthenticationPrincipal UserDetails principal) throws IOException {

        String userId = principal.getUsername();
        List<IngestionResult> results = new java.util.ArrayList<>();

        for (MultipartFile file : files) {
            validateFile(file);
            results.add(ingestionService.ingest(file, userId, sessionId));
        }

        return ResponseEntity.ok(results);
    }

    @DeleteMapping("/documents/{docId}")
    public ResponseEntity<Void> deleteDocument(@PathVariable String docId,
            @AuthenticationPrincipal UserDetails principal) {
        log.info("[RAG] Delete document: docId={}, user={}", docId, principal.getUsername());
        ingestionService.deleteDocument(docId);
        return ResponseEntity.noContent().build();
    }

    private void validateFile(MultipartFile file) {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("File is empty");
        }
        if (file.getSize() > 50 * 1024 * 1024) {
            throw new IllegalArgumentException("File too large (max 50MB)");
        }
        String ct = file.getContentType();
        if (ct != null && !ALLOWED_TYPES.contains(ct)) {
            throw new IllegalArgumentException("Unsupported file type: " + ct);
        }
    }
}
