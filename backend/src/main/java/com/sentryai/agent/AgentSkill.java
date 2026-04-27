package com.sentryai.agent;

import java.util.Map;

/**
 * Agent skill interface.
 * Skills are pluggable modules invoked by the AgentOrchestrator
 * as part of the tool-calling / function-calling pattern.
 */
public interface AgentSkill {

    /**
     * Unique skill identifier used in tool definitions.
     */
    String getName();

    /**
     * Human-readable description sent to the LLM in the system prompt
     * so it knows when to invoke this skill.
     */
    String getDescription();

    /**
     * Execute the skill with the given context.
     *
     * @param context  map of input parameters determined by the agent
     * @return         SkillResult containing output and metadata
     */
    SkillResult execute(Map<String, Object> context);

    /**
     * JSON schema describing the parameters this skill accepts.
     * Used to populate function-calling tool definitions.
     */
    String getParameterSchema();

    /**
     * Whether this skill is currently active.
     */
    default boolean isEnabled() { return true; }
}
