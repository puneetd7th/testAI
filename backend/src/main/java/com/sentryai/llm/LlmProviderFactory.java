package com.sentryai.llm;

import com.sentryai.repository.LlmProviderConfigRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.azure.openai.AzureOpenAiChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Strategy registry for LLM providers.
 *
 * <p>On startup, registers all available providers from Spring AI auto-configuration.
 * At runtime, the active provider is resolved via:
 * 1. Per-request override
 * 2. DB-driven config (LlmProviderConfig table)
 * 3. YAML sentryai.active-provider fallback
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LlmProviderFactory {

    private final OpenAiChatModel openAiChatModel;
    private final AzureOpenAiChatModel azureOpenAiChatModel;
    private final OllamaChatModel ollamaChatModel;
    private final GoogleGenAiChatModel googleGenAiChatModel;
    private final LlmProviderConfigRepository providerConfigRepository;

    @Value("${sentryai.active-provider:OPENAI}")
    private String defaultProviderName;

    @Value("${spring.ai.azure.openai.chat.options.deployment-name:gpt-4o}")
    private String azureDeploymentName;

    @Value("${spring.ai.ollama.chat.options.model:llama3.2}")
    private String ollamaModel;

    private final Map<String, LlmProvider> registry = new ConcurrentHashMap<>();

    @PostConstruct
    public void initProviders() {
        registry.put("OPENAI", new OpenAiProvider(openAiChatModel));
        registry.put("AZURE_OPENAI", new AzureOpenAiProvider(azureOpenAiChatModel, azureDeploymentName));
        registry.put("OLLAMA", new OllamaProvider(ollamaChatModel, ollamaModel));
        registry.put("GEMINI", new GeminiProvider(googleGenAiChatModel));
        log.info("LlmProviderFactory initialized. Available providers: {}", registry.keySet());
    }

    /**
     * Resolve the active LLM provider.
     * Priority: explicit override → DB config → YAML default.
     */
    public LlmProvider getProvider() {
        return getProvider(null);
    }

    public LlmProvider getProvider(String providerOverride) {
        String name = resolveProviderName(providerOverride);
        LlmProvider provider = registry.get(name.toUpperCase());
        if (provider == null) {
            log.warn("Provider '{}' not found, falling back to OPENAI", name);
            provider = registry.get("OPENAI");
        }
        return provider;
    }

    private String resolveProviderName(String override) {
        if (override != null && !override.isBlank()) return override;

        // Check DB for active provider setting
        return providerConfigRepository.findActiveProvider()
                .map(config -> config.getProviderName())
                .orElse(defaultProviderName);
    }

    /**
     * Register a new provider at runtime (e.g., after admin adds config).
     */
    public void registerProvider(String name, LlmProvider provider) {
        registry.put(name.toUpperCase(), provider);
        log.info("Dynamically registered provider: {}", name);
    }

    /**
     * Remove a provider (e.g., admin disables it).
     */
    public void unregisterProvider(String name) {
        registry.remove(name.toUpperCase());
        log.info("Unregistered provider: {}", name);
    }

    public Map<String, Boolean> getProviderHealthStatus() {
        Map<String, Boolean> status = new ConcurrentHashMap<>();
        registry.forEach((name, provider) -> {
            try {
                status.put(name, provider.isHealthy());
            } catch (Exception e) {
                status.put(name, false);
            }
        });
        return status;
    }
}
