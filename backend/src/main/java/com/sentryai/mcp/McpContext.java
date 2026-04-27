package com.sentryai.mcp;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Structured context returned by an MCP connector.
 * Includes raw data, summary, and metadata for prompt enrichment.
 */
@Data
@Builder
public class McpContext {

    /** Connector that produced this context */
    private String source;

    /** Human-readable summary for prompt injection */
    private String summary;

    /** Raw data payload (JSON, logs, query results) */
    private String rawData;

    /** Structured key-value metadata */
    private Map<String, Object> metadata;

    /** Individual records/documents returned */
    private List<Map<String, Object>> records;

    /** Whether the fetch was successful */
    private boolean success;

    /** Error message if fetch failed */
    private String errorMessage;

    /** Fetch timestamp */
    @Builder.Default
    private Instant fetchedAt = Instant.now();

    /**
     * Format context for prompt injection.
     * Returns a formatted string suitable for inclusion in the system/context prompt.
     */
    public String toPromptText() {
        if (!success) {
            return String.format("[%s] Context unavailable: %s", source, errorMessage);
        }
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("=== Context from %s ===\n", source));
        sb.append(summary).append("\n");
        if (rawData != null && !rawData.isBlank()) {
            sb.append("\nData:\n").append(rawData).append("\n");
        }
        sb.append("=== End of ").append(source).append(" context ===");
        return sb.toString();
    }

    public static McpContext error(String source, String message) {
        return McpContext.builder()
                .source(source)
                .success(false)
                .errorMessage(message)
                .build();
    }
}
