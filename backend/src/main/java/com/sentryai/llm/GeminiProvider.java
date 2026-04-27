package com.sentryai.llm;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.*;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import reactor.core.publisher.Flux;

import java.util.List;

/**
 * Google Gemini LLM provider implementation using Spring AI Google GenAI.
 */
@Slf4j
public class GeminiProvider implements LlmProvider {

    private final ChatClient chatClient;
    private final ChatModel chatModel;

    public GeminiProvider(ChatModel chatModel) {
        this.chatModel = chatModel;
        this.chatClient = ChatClient.builder(chatModel).build();
    }

    @Override
    public String getProviderName() {
        return "GEMINI";
    }

    @Override
    public String chat(List<LlmMessage> messages, LlmOptions options) {
        log.debug("[Gemini] Sending chat request with {} messages", messages.size());
        Prompt prompt = buildPrompt(messages, options);

        return chatClient.prompt(prompt)
                .call()
                .content();
    }

    @Override
    public Flux<String> stream(List<LlmMessage> messages, LlmOptions options) {
        log.debug("[Gemini] Starting stream request with {} messages", messages.size());
        Prompt prompt = buildPrompt(messages, options);

        return chatClient.prompt(prompt)
                .stream()
                .content();
    }

    @Override
    public int getTokenLimit() {
        return 1_000_000; // Gemini 1.5 Flash/Pro context
    }

    @Override
    public boolean isHealthy() {
        try {
            chatModel.call(new Prompt(List.of(new UserMessage("ping"))));
            return true;
        } catch (Exception e) {
            log.warn("[Gemini] Health check failed: {}", e.getMessage());
            return false;
        }
    }

    private Prompt buildPrompt(List<LlmMessage> messages, LlmOptions options) {
        List<Message> springMessages = messages.stream()
                .map(this::toSpringMessage)
                .toList();

        GoogleGenAiChatOptions chatOptions = GoogleGenAiChatOptions.builder()
                .temperature(options.getTemperature())
                .maxOutputTokens(options.getMaxTokens())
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
