package com.sentryai.rag;

import lombok.Builder;
import lombok.Data;

/**
 * Result of a document ingestion operation.
 */
@Data
@Builder
public class IngestionResult {
    private String documentId;
    private String fileName;
    private int chunkCount;
    private String userId;
}
