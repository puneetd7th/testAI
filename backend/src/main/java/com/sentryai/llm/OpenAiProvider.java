package com.sentryai.llm;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.*;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatOptions;
import reactor.core.publisher.Flux;

import java.util.List;

/**
 * OpenAI LLM provider implementation using Spring AI ChatClient.
 * Supports GPT-4o, GPT-4-turbo, GPT-3.5-turbo models.
 */
@Slf4j
public class OpenAiProvider implements LlmProvider {

    private final ChatClient chatClient;
    private final ChatModel chatModel;
    private final int tokenLimit;

    public OpenAiProvider(ChatModel chatModel) {
        this.chatModel = chatModel;
        this.chatClient = ChatClient.builder(chatModel).build();
        this.tokenLimit = 128_000; // GPT-4o context
    }

    @Override
    public String getProviderName() {
        return "OPENAI";
    }

    @Override
    public String chat(List<LlmMessage> messages, LlmOptions options) {
        log.debug("[OpenAI] Sending chat request with {} messages", messages.size());
        Prompt prompt = buildPrompt(messages, options);

        return chatClient.prompt(prompt)
                .call()
                .content();
    }

    @Override
    public Flux<String> stream(List<LlmMessage> messages, LlmOptions options) {
        log.debug("[OpenAI] Starting stream request with {} messages", messages.size());
        Prompt prompt = buildPrompt(messages, options);

        return chatClient.prompt(prompt)
                .stream()
                .content();
    }

    @Override
    public int getTokenLimit() {
        return tokenLimit;
    }

    @Override
    public boolean isHealthy() {
        try {
            chatModel.call(new Prompt(List.of(new UserMessage("ping"))));
            return true;
        } catch (Exception e) {
            log.warn("[OpenAI] Health check failed: {}", e.getMessage());
            return false;
        }
    }

    private Prompt buildPrompt(List<LlmMessage> messages, LlmOptions options) {
        List<Message> springMessages = messages.stream()
                .map(this::toSpringMessage)
                .toList();

        OpenAiChatOptions chatOptions = OpenAiChatOptions.builder()
                .temperature(options.getTemperature())
                .maxTokens(options.getMaxTokens())
                .topP(options.getTopP())
                .build();

        return new Prompt(springMessages, chatOptions);
    }

    private Message toSpringMessage(LlmMessage msg) {
        return switch (msg.getRole()) {
            case SYSTEM -> new SystemMessage(msg.getContent());
            case USER -> new UserMessage(msg.getContent());
            case ASSISTANT -> new AssistantMessage(msg.getContent());
            case TOOL -> new UserMessage("[Tool: " + msg.getToolName() + "]\n" + msg.getContent());
        };
    }
}
