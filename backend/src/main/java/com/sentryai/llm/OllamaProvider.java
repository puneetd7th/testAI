package com.sentryai.llm;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.*;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.ollama.api.OllamaOptions;
import reactor.core.publisher.Flux;

import java.util.List;

/**
 * Ollama provider for local model inference.
 * Supports llama3.2, mistral, phi3, codellama, etc.
 */
@Slf4j
public class OllamaProvider implements LlmProvider {

    private final ChatClient chatClient;
    private final ChatModel chatModel;
    private final String modelName;

    public OllamaProvider(ChatModel chatModel, String modelName) {
        this.chatModel = chatModel;
        this.chatClient = ChatClient.builder(chatModel).build();
        this.modelName = modelName;
    }

    @Override
    public String getProviderName() {
        return "OLLAMA";
    }

    @Override
    public String chat(List<LlmMessage> messages, LlmOptions options) {
        log.debug("[Ollama] Chat request model={}", modelName);
        Prompt prompt = buildPrompt(messages, options);
        return chatClient.prompt(prompt).call().content();
    }

    @Override
    public Flux<String> stream(List<LlmMessage> messages, LlmOptions options) {
        log.debug("[Ollama] Stream request model={}", modelName);
        Prompt prompt = buildPrompt(messages, options);
        return chatClient.prompt(prompt).stream().content();
    }

    @Override
    public int getTokenLimit() {
        return 8192; // conservative default for local models
    }

    @Override
    public boolean isHealthy() {
        try {
            chatModel.call(new Prompt(List.of(new UserMessage("Hi"))));
            return true;
        } catch (Exception e) {
            log.warn("[Ollama] Health check failed — is Ollama running? {}", e.getMessage());
            return false;
        }
    }

    private Prompt buildPrompt(List<LlmMessage> messages, LlmOptions options) {
        List<Message> springMessages = messages.stream()
                .map(msg -> switch (msg.getRole()) {
                    case SYSTEM -> (Message) new SystemMessage(msg.getContent());
                    case USER -> new UserMessage(msg.getContent());
                    case ASSISTANT -> new AssistantMessage(msg.getContent());
                    case TOOL -> new UserMessage("[Tool: " + msg.getToolName() + "]\n" + msg.getContent());
                }).toList();

        OllamaOptions ollamaOptions = OllamaOptions.builder()
                .model(options.getModelOverride() != null ? options.getModelOverride() : modelName)
                .temperature(options.getTemperature())
                .build();

        return new Prompt(springMessages, ollamaOptions);
    }
}
