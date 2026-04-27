package com.sentryai.service;

import com.sentryai.agent.SkillResult;
import com.sentryai.rag.RagChunk;
import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * Chat response DTO returned by the orchestration service.
 */
@Data
@Builder
public class ChatResponse {
    private String answer;
    private String sessionId;
    private String provider;
    private List<SkillResult> toolCalls;
    private List<RagChunk> ragSources;
}
