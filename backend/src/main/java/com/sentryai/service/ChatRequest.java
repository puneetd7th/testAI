package com.sentryai.service;

import com.sentryai.agent.SkillResult;
import com.sentryai.rag.RagChunk;
import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * Inbound chat request DTO.
 */
@Data
@Builder
public class ChatRequest {
    private String userMessage;
    private String sessionId;
    private String userId;
    private String providerOverride;  // optional: force specific LLM
    private Double temperature;
    private Integer maxTokens;
    private boolean streamingEnabled;
}
