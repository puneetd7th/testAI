package com.sentryai.agent;

import lombok.Builder;
import lombok.Data;

import java.util.Map;

/**
 * Result returned by an AgentSkill execution.
 */
@Data
@Builder
public class SkillResult {

    /** Human-readable output for the LLM to use in its response */
    private String output;

    /** Structured data for UI display (e.g., tool-call metadata) */
    private Map<String, Object> metadata;

    /** Whether the skill executed successfully */
    private boolean success;

    /** Error details if execution failed */
    private String error;

    /** Skill that produced this result */
    private String skillName;

    public static SkillResult success(String skillName, String output) {
        return SkillResult.builder()
                .skillName(skillName)
                .success(true)
                .output(output)
                .build();
    }

    public static SkillResult success(String skillName, String output, Map<String, Object> metadata) {
        return SkillResult.builder()
                .skillName(skillName)
                .success(true)
                .output(output)
                .metadata(metadata)
                .build();
    }

    public static SkillResult failure(String skillName, String error) {
        return SkillResult.builder()
                .skillName(skillName)
                .success(false)
                .error(error)
                .output("Skill execution failed: " + error)
                .build();
    }
}
