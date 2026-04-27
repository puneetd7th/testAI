package com.sentryai.agent;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sentryai.llm.LlmMessage;
import com.sentryai.llm.LlmOptions;
import com.sentryai.llm.LlmProvider;
import com.sentryai.llm.LlmProviderFactory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Agent Orchestrator — the "brain" of SentryAI.
 *
 * <p>Implements a ReAct-style (Reason + Act) loop:
 * 1. Sends user query + tool descriptions to LLM
 * 2. LLM decides whether to call a skill or answer directly
 * 3. If tool_call → dispatch to AgentSkill, inject result
 * 4. Repeat up to maxIterations or until LLM gives final answer
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AgentOrchestrator {

    private final LlmProviderFactory providerFactory;
    private final List<AgentSkill> skills;
    private final ObjectMapper objectMapper;

    @Value("${sentryai.agent.max-iterations:5}")
    private int maxIterations;

    @Value("${sentryai.agent.timeout-seconds:30}")
    private int timeoutSeconds;

    private Map<String, AgentSkill> skillMap;

    @PostConstruct
    public void init() {
        skillMap = skills.stream()
                .filter(AgentSkill::isEnabled)
                .collect(Collectors.toMap(AgentSkill::getName, s -> s));
        log.info("AgentOrchestrator initialized with {} skills: {}", skillMap.size(), skillMap.keySet());
    }

    /**
     * Run the agent loop for a given set of messages.
     * Returns the final LLM response with all tool calls resolved.
     *
     * @param messages conversation messages including system + user
     * @param options  LLM options
     * @return AgentResult containing final answer and tool call history
     */
    public AgentResult run(List<LlmMessage> messages, LlmOptions options) {
        LlmProvider provider = providerFactory.getProvider();
        List<LlmMessage> workingMessages = new ArrayList<>(messages);
        List<SkillResult> toolCallHistory = new ArrayList<>();

        // Inject tool descriptions into system prompt
        workingMessages.set(0, enhanceSystemPrompt(workingMessages.get(0)));

        for (int i = 0; i < maxIterations; i++) {
            log.debug("[Agent] Iteration {}/{}", i + 1, maxIterations);

            String response = provider.chat(workingMessages, options);

            // Check if LLM wants to call a tool
            Optional<ToolCall> toolCall = parseToolCall(response);

            if (toolCall.isEmpty()) {
                // No tool call — final answer
                log.debug("[Agent] Final answer after {} iterations", i + 1);
                return AgentResult.builder()
                        .finalAnswer(response)
                        .toolCallHistory(toolCallHistory)
                        .iterations(i + 1)
                        .build();
            }

            // Execute skill
            ToolCall call = toolCall.get();
            log.info("[Agent] Tool call requested: skill={}, params={}", call.skillName(), call.parameters());

            SkillResult skillResult = executeSkill(call);
            toolCallHistory.add(skillResult);

            // Add tool result to message history
            workingMessages.add(LlmMessage.assistant(response));
            workingMessages.add(LlmMessage.tool(call.skillName(), skillResult.getOutput()));
        }

        // Max iterations reached
        String finalResponse = provider.chat(workingMessages, options);
        return AgentResult.builder()
                .finalAnswer(finalResponse)
                .toolCallHistory(toolCallHistory)
                .iterations(maxIterations)
                .build();
    }

    private LlmMessage enhanceSystemPrompt(LlmMessage systemMsg) {
        StringBuilder toolDefs = new StringBuilder("\n\n## Available Tools\n");
        skillMap.values().forEach(skill -> {
            toolDefs.append(String.format("""
                    ### %s
                    %s
                    Parameters: %s
                    
                    To use this tool, respond EXACTLY with:
                    TOOL_CALL: {"skill": "%s", "parameters": {...}}
                    
                    """, skill.getName(), skill.getDescription(),
                    skill.getParameterSchema(), skill.getName()));
        });
        toolDefs.append("""
                If you don't need a tool, respond normally.
                After receiving tool results, synthesize a final answer.
                """);

        return LlmMessage.system(systemMsg.getContent() + toolDefs);
    }

    private Optional<ToolCall> parseToolCall(String response) {
        if (response == null || !response.contains("TOOL_CALL:")) {
            return Optional.empty();
        }
        try {
            int start = response.indexOf("TOOL_CALL:") + "TOOL_CALL:".length();
            String jsonStr = response.substring(start).trim();
            // Find the JSON object
            int end = findJsonEnd(jsonStr, 0);
            if (end == -1) return Optional.empty();
            jsonStr = jsonStr.substring(0, end + 1);

            Map<String, Object> parsed = objectMapper.readValue(jsonStr, new TypeReference<>() {});
            String skillName = (String) parsed.get("skill");
            @SuppressWarnings("unchecked")
            Map<String, Object> params = (Map<String, Object>) parsed.getOrDefault("parameters", Map.of());

            return Optional.of(new ToolCall(skillName, params));
        } catch (Exception e) {
            log.warn("[Agent] Failed to parse tool call from response: {}", e.getMessage());
            return Optional.empty();
        }
    }

    private SkillResult executeSkill(ToolCall call) {
        AgentSkill skill = skillMap.get(call.skillName());
        if (skill == null) {
            return SkillResult.failure(call.skillName(), "Unknown skill: " + call.skillName());
        }
        try {
            return skill.execute(call.parameters());
        } catch (Exception e) {
            log.error("[Agent] Skill execution failed: {}", call.skillName(), e);
            return SkillResult.failure(call.skillName(), e.getMessage());
        }
    }

    private int findJsonEnd(String s, int start) {
        int depth = 0;
        for (int i = start; i < s.length(); i++) {
            if (s.charAt(i) == '{') depth++;
            else if (s.charAt(i) == '}') {
                depth--;
                if (depth == 0) return i;
            }
        }
        return -1;
    }

    private record ToolCall(String skillName, Map<String, Object> parameters) {}
}
