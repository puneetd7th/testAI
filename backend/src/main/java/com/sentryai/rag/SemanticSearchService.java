package com.sentryai.rag;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * Semantic Search Service.
 * Performs similarity search against PGVector to retrieve
 * relevant document chunks for prompt augmentation.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SemanticSearchService {

    private final VectorStore vectorStore;

    @Value("${sentryai.rag.top-k:5}")
    private int topK;

    @Value("${sentryai.rag.similarity-threshold:0.75}")
    private double similarityThreshold;

    /**
     * Find top-K most similar document chunks for a query.
     *
     * @param query     user's natural language query
     * @param userId    filter by user (optional, pass null for global)
     * @param sessionId filter by session scope (optional)
     * @return list of relevant document chunks
     */
    public List<RagChunk> search(String query, String userId, String sessionId) {
        log.debug("[RAG-Search] query='{}', user={}, session={}", query, userId, sessionId);

        SearchRequest requestBuilder = SearchRequest.builder()
                .query(query)
                .topK(topK)
                .similarityThreshold(similarityThreshold)
                .build();

        // Build metadata filter
        if (userId != null && sessionId != null) {
            FilterExpressionBuilder b = new FilterExpressionBuilder();
            requestBuilder = SearchRequest.from(requestBuilder)
                    .filterExpression(b.and(b.eq("user_id", userId), b.eq("session_id", sessionId)).build())
                    .build();
        } else if (userId != null) {
            FilterExpressionBuilder b = new FilterExpressionBuilder();
            requestBuilder = SearchRequest.from(requestBuilder)
                    .filterExpression(b.eq("user_id", userId).build())
                    .build();
        }

        List<Document> results = vectorStore.similaritySearch(requestBuilder);
        log.debug("[RAG-Search] Found {} chunks", results.size());

        return results.stream()
                .map(doc -> RagChunk.builder()
                        .content(doc.getText())
                        .documentId((String) doc.getMetadata().get("doc_id"))
                        .fileName((String) doc.getMetadata().get("file_name"))
                        .score(extractScore(doc))
                        .metadata(doc.getMetadata())
                        .build())
                .toList();
    }

    /**
     * Format RAG chunks into a context string for prompt injection.
     */
    public String formatForPrompt(List<RagChunk> chunks) {
        if (chunks.isEmpty())
            return "";

        StringBuilder sb = new StringBuilder("=== Retrieved Document Context ===\n");
        for (int i = 0; i < chunks.size(); i++) {
            RagChunk chunk = chunks.get(i);
            sb.append(String.format("[Source %d: %s (score: %.2f)]\n",
                    i + 1, chunk.getFileName(), chunk.getScore()));
            sb.append(chunk.getContent()).append("\n\n");
        }
        sb.append("=== End of Document Context ===\n");
        return sb.toString();
    }

    private double extractScore(Document doc) {
        Object score = doc.getMetadata().get("distance");
        if (score instanceof Number n)
            return 1.0 - n.doubleValue(); // convert distance to similarity
        return 0.0;
    }
}
