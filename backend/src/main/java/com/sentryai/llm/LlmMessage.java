package com.sentryai.llm;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Represents a single message in a conversation.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LlmMessage {

    public enum Role {
        SYSTEM, USER, ASSISTANT, TOOL
    }

    private Role role;
    private String content;

    /** Optional: tool call name (for TOOL role) */
    private String toolName;

    public static LlmMessage system(String content) {
        return LlmMessage.builder().role(Role.SYSTEM).content(content).build();
    }

    public static LlmMessage user(String content) {
        return LlmMessage.builder().role(Role.USER).content(content).build();
    }

    public static LlmMessage assistant(String content) {
        return LlmMessage.builder().role(Role.ASSISTANT).content(content).build();
    }

    public static LlmMessage tool(String toolName, String content) {
        return LlmMessage.builder().role(Role.TOOL).toolName(toolName).content(content).build();
    }
}
