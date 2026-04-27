package com.sentryai.rag;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.ExtractedTextFormatter;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.reader.pdf.config.PdfDocumentReaderConfig;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Document Ingestion Service.
 * Handles upload → parse → chunk → embed → store pipeline for RAG.
 * Supports PDF, TXT, DOCX via Spring AI document readers.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentIngestionService {

    private final VectorStore vectorStore;
    private final com.sentryai.repository.RagDocumentRepository documentRepo;
    private final com.sentryai.repository.UserRepository userRepo;

    @Value("${sentryai.rag.chunk-size:800}")
    private int chunkSize;

    @Value("${sentryai.rag.chunk-overlap:100}")
    private int chunkOverlap;

    /**
     * Ingest a multipart file upload into the vector store.
     *
     * @param file       uploaded file
     * @param userEmail  owner's email (from security context)
     * @param sessionId  optional: scope document to a session
     * @return           document ID and chunk count
     */
    public IngestionResult ingest(MultipartFile file, String userEmail, String sessionId) throws IOException {
        log.info("[RAG] Ingesting file='{}' size={}KB for user={}",
                file.getOriginalFilename(), file.getSize() / 1024, userEmail);

        UUID userId = userRepo.findByEmail(userEmail)
                .map(com.sentryai.model.User::getId)
                .orElseThrow(() -> new RuntimeException("User not found: " + userEmail));

        UUID docUuid = UUID.randomUUID();
        String docId = docUuid.toString();
        String fileName = file.getOriginalFilename();
        String contentType = file.getContentType();

        // Step 1: Parse document based on content type
        List<Document> rawDocs = parseDocument(file, fileName);
        log.debug("[RAG] Parsed {} raw document sections", rawDocs.size());

        // Step 2: Chunk with overlap
        TokenTextSplitter splitter = new TokenTextSplitter(chunkSize, chunkOverlap, 5, 10_000, true);
        List<Document> chunks = splitter.apply(rawDocs);
        log.debug("[RAG] Created {} chunks", chunks.size());

        // Step 3: Enrich metadata
        chunks.forEach(chunk -> {
            chunk.getMetadata().put("doc_id", docId);
            chunk.getMetadata().put("file_name", fileName);
            chunk.getMetadata().put("user_id", userId.toString());
            if (sessionId != null) chunk.getMetadata().put("session_id", sessionId);
            chunk.getMetadata().put("content_type", contentType);
        });

        // Step 4: Embed + store (Spring AI handles embedding automatically)
        vectorStore.add(chunks);
        
        // Step 5: Save record to DB
        com.sentryai.model.RagDocument docRecord = com.sentryai.model.RagDocument.builder()
                .id(docUuid)
                .userId(userId)
                .fileName(fileName)
                .fileType(contentType)
                .fileSize(file.getSize())
                .build();
        documentRepo.save(docRecord);
        
        log.info("[RAG] Stored {} chunks for docId={}", chunks.size(), docId);

        return IngestionResult.builder()
                .documentId(docId)
                .fileName(fileName)
                .chunkCount(chunks.size())
                .userId(userId.toString())
                .build();
    }

    private List<Document> parseDocument(MultipartFile file, String fileName) throws IOException {
        String name = (fileName != null ? fileName : "").toLowerCase();

        if (name.endsWith(".pdf")) {
            Resource resource = file.getResource();
            PdfDocumentReaderConfig config = PdfDocumentReaderConfig.builder()
                    .withPageExtractedTextFormatter(ExtractedTextFormatter.defaults())
                    .withPagesPerDocument(1)
                    .build();
            return new PagePdfDocumentReader(resource, config).get();
        } else if (name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".gif") || name.endsWith(".webp")) {
            // Image handling - use Tika to extract metadata/text
            Resource resource = file.getResource();
            List<Document> docs = new TikaDocumentReader(resource).get();
            if (docs.isEmpty()) {
                // If Tika returns nothing for an image, create a placeholder with file info
                return List.of(new Document("Image file: " + fileName + " (Type: " + file.getContentType() + ")", Map.of("type", "image")));
            }
            return docs;
        } else {
            // TXT, DOCX, HTML via Apache Tika
            Resource resource = file.getResource();
            return new TikaDocumentReader(resource).get();
        }
    }

    private final org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    /**
     * Delete all chunks for a given document ID from the vector store and the repo.
     */
    public void deleteDocument(String docId) {
        // 1. Remove from vector store (based on metadata doc_id)
        // Spring AI doesn't have a clean "delete by metadata" yet, so we use SQL
        String sql = "DELETE FROM vector_store_v2 WHERE (metadata->>'doc_id') = ?";
        int deletedChunks = jdbcTemplate.update(sql, docId);
        
        // 2. Remove from RAG documents table
        documentRepo.deleteById(UUID.fromString(docId));
        
        log.info("[RAG] Deleted document docId={} ({} chunks removed)", docId, deletedChunks);
    }
}
