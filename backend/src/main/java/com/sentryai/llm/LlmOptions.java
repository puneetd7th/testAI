package com.sentryai.llm;

import lombok.Builder;
import lombok.Data;

/**
 * Runtime options that override default LLM configuration per-request.
 */
@Data
@Builder
public class LlmOptions {

    @Builder.Default
    private Double temperature = 0.7;

    @Builder.Default
    private Integer maxTokens = 4096;

    @Builder.Default
    private Double topP = 1.0;

    /** Stop sequences to terminate generation */
    private String[] stopSequences;

    /** Model override (useful for fallback scenarios) */
    private String modelOverride;

    public static LlmOptions defaults() {
        return LlmOptions.builder().build();
    }

    public static LlmOptions creative() {
        return LlmOptions.builder().temperature(0.9).build();
    }

    public static LlmOptions precise() {
        return LlmOptions.builder().temperature(0.1).build();
    }
}
