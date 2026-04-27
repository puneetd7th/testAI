package com.sentryai.agent;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * Result of an agent orchestration run.
 */
@Data
@Builder
public class AgentResult {

    /** Final answer to present to the user */
    private String finalAnswer;

    /** All tool/skill calls made during the run */
    private List<SkillResult> toolCallHistory;

    /** Number of LLM iterations performed */
    private int iterations;

    public boolean hadToolCalls() {
        return toolCallHistory != null && !toolCallHistory.isEmpty();
    }
}
