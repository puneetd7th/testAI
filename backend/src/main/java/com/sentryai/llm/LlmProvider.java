package com.sentryai.llm;

import reactor.core.publisher.Flux;

import java.util.List;

/**
 * Strategy interface for all LLM provider implementations.
 * Each provider (OpenAI, Azure, Ollama) implements this contract.
 */
public interface LlmProvider {

    /**
     * Unique name identifying this provider (e.g., "OPENAI", "AZURE_OPENAI", "OLLAMA")
     */
    String getProviderName();

    /**
     * Synchronous chat completion.
     *
     * @param messages  ordered list of conversation messages
     * @param options   runtime overrides (temperature, maxTokens, etc.)
     * @return          assistant response text
     */
    String chat(List<LlmMessage> messages, LlmOptions options);

    /**
     * Streaming chat completion via reactive Flux.
     * Each emitted string is a partial token/chunk.
     *
     * @param messages  ordered list of conversation messages
     * @param options   runtime overrides
     * @return          reactive stream of text chunks
     */
    Flux<String> stream(List<LlmMessage> messages, LlmOptions options);

    /**
     * Maximum context window (input + output tokens) for this provider/model.
     */
    int getTokenLimit();

    /**
     * Whether this provider is currently healthy and reachable.
     */
    boolean isHealthy();
}
