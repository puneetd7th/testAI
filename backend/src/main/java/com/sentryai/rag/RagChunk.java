package com.sentryai.rag;

import lombok.Builder;
import lombok.Data;

import java.util.Map;

/**
 * A single retrieved document chunk from the vector store.
 */
@Data
@Builder
public class RagChunk {
    private String content;
    private String documentId;
    private String fileName;
    private double score;
    private Map<String, Object> metadata;
}
