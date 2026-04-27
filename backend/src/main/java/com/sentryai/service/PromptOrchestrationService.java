package com.sentryai.service;

import com.sentryai.agent.AgentOrchestrator;
import com.sentryai.agent.AgentResult;
import com.sentryai.llm.LlmMessage;
import com.sentryai.llm.LlmOptions;
import com.sentryai.llm.LlmProvider;
import com.sentryai.llm.LlmProviderFactory;
import com.sentryai.mcp.McpConnectorRegistry;
import com.sentryai.mcp.McpContext;
import com.sentryai.model.ChatMessage;
import com.sentryai.rag.RagChunk;
import com.sentryai.rag.SemanticSearchService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Prompt Orchestration Service — the pipeline coordinator.
 *
 * <p>Assembly order:
 * 1. System prompt (persona + instructions)
 * 2. RAG context (retrieved document chunks)
 * 3. MCP context (external connector data)
 * 4. Conversation history (sliding window)
 * 5. Current user message
 * → Final prompt → LLM (or Agent)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PromptOrchestrationService {

    private static final String SYSTEM_TEMPLATE = """
            You are SentryAI, an advanced AI assistant with access to real-time data tools.
            You are helpful, precise, and honest. You cite sources when using retrieved documents.
            When you use a tool, explain what you are doing and why.
            Always respond in a clear, structured way using markdown where appropriate.
            Current date/time: %s
            """;

    private final LlmProviderFactory providerFactory;
    private final AgentOrchestrator agentOrchestrator;
    private final SemanticSearchService semanticSearchService;
    private final McpConnectorRegistry mcpConnectorRegistry;
    private final ConversationMemoryService memoryService;
    private final ObjectMapper objectMapper;
    public ChatResponse chat(ChatRequest request) {
        try {
            List<LlmMessage> messages = buildMessages(request);
            LlmOptions options = buildOptions(request);

            AgentResult result = agentOrchestrator.run(messages, options);

            // Persist messages
            memoryService.saveUserMessage(request.getSessionId(), request.getUserMessage());
            String toolCallsJson = serializeToolCalls(result);
            memoryService.saveAssistantMessage(
                    request.getSessionId(), result.getFinalAnswer(), toolCallsJson);

            // Auto-title session on first message
            if (memoryService.getSessionHistory(request.getSessionId()).size() <= 2) {
                memoryService.updateSessionTitle(request.getSessionId(),
                        request.getUserMessage());
            }

            // Collect RAG chunks for response
            List<RagChunk> ragChunks = semanticSearchService.search(
                    request.getUserMessage(), request.getUserId(), request.getSessionId());

            return ChatResponse.builder()
                    .answer(result.getFinalAnswer())
                    .toolCalls(result.getToolCallHistory())
                    .ragSources(ragChunks)
                    .sessionId(request.getSessionId())
                    .provider(providerFactory.getProvider().getProviderName())
                    .build();

        } catch (Exception e) {
            log.error("[Orchestrator] Chat failed", e);
            throw new RuntimeException("Chat processing failed: " + e.getMessage(), e);
        }
    }

    /**
     * Streaming chat — returns Flux of token chunks for SSE.
     */
    public Flux<String> stream(ChatRequest request) {
        return Flux.create(sink -> {
            try {
                List<LlmMessage> messages = buildMessages(request);
                LlmOptions options = buildOptions(request);
                LlmProvider provider = providerFactory.getProvider(request.getProviderOverride());

                // Save user message immediately
                memoryService.saveUserMessage(request.getSessionId(), request.getUserMessage());

                StringBuilder fullResponse = new StringBuilder();

                provider.stream(messages, options)
                        .doOnNext(chunk -> {
                            fullResponse.append(chunk);
                            sink.next(chunk);
                        })
                        .doOnComplete(() -> {
                            // Save complete assistant response
                            memoryService.saveAssistantMessage(
                                    request.getSessionId(), fullResponse.toString(), null);
                            
                            // Auto-title session on first message
                            if (memoryService.getSessionHistory(request.getSessionId()).size() <= 2) {
                                memoryService.updateSessionTitle(request.getSessionId(), request.getUserMessage());
                            }
                            
                            sink.complete();
                        })
                        .doOnError(e -> {
                            log.error("[Orchestrator] Stream error", e);
                            sink.error(e);
                        })
                        .subscribe();

            } catch (Exception e) {
                log.error("[Orchestrator] Stream setup failed", e);
                sink.error(e);
            }
        });
    }

    // ─── Private helpers ────────────────────────────────────────────────────

    private List<LlmMessage> buildMessages(ChatRequest request) {
        List<LlmMessage> messages = new ArrayList<>();

        // 1. System prompt
        String systemContent = String.format(SYSTEM_TEMPLATE,
                java.time.ZonedDateTime.now());

        // 2. RAG context
        List<RagChunk> ragChunks = semanticSearchService.search(
                request.getUserMessage(), request.getUserId(), request.getSessionId());
        if (!ragChunks.isEmpty()) {
            systemContent += "\n" + semanticSearchService.formatForPrompt(ragChunks);
        }

        // 3. MCP context (for enabled connectors in auto-inject mode)
        String mcpContext = buildMcpContext(request.getUserMessage());
        if (!mcpContext.isBlank()) {
            systemContent += "\n" + mcpContext;
        }

        messages.add(LlmMessage.system(systemContent));

        // 4. Conversation history
        messages.addAll(memoryService.getContextWindow(request.getSessionId()));

        // 5. Current user message
        messages.add(LlmMessage.user(request.getUserMessage()));

        log.debug("[Orchestrator] Built prompt: {} messages, systemLen={}",
                messages.size(), systemContent.length());
        return messages;
    }

    private String buildMcpContext(String userMessage) {
        // Auto-inject MCP context from enabled connectors that match the query
        return mcpConnectorRegistry.getEnabledConnectors().stream()
                .filter(c -> {
                    // Simple heuristic: check connector name keywords in user message
                    String msg = userMessage.toLowerCase();
                    return switch (c.getName()) {
                        case "splunk" -> msg.contains("log") || msg.contains("error") || msg.contains("exception");
                        case "database" -> false; // Only on explicit tool call
                        case "rest-api" -> false; // Only on explicit tool call
                        default -> false;
                    };
                })
                .map(c -> {
                    try {
                        McpContext ctx = c.fetchContext(userMessage, Map.of());
                        return ctx.toPromptText();
                    } catch (Exception e) {
                        log.warn("[Orchestrator] MCP auto-inject failed for {}: {}", c.getName(), e.getMessage());
                        return "";
                    }
                })
                .collect(Collectors.joining("\n"));
    }

    private LlmOptions buildOptions(ChatRequest request) {
        return LlmOptions.builder()
                .temperature(request.getTemperature() != null ? request.getTemperature() : 0.7)
                .maxTokens(request.getMaxTokens() != null ? request.getMaxTokens() : 4096)
                .build();
    }

    private String serializeToolCalls(AgentResult result) {
        if (!result.hadToolCalls()) return null;
        try {
            return objectMapper.writeValueAsString(result.getToolCallHistory());
        } catch (Exception e) {
            return null;
        }
    }
}
