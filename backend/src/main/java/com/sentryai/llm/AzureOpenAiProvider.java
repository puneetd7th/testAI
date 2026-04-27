package com.sentryai.llm;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.azure.openai.AzureOpenAiChatOptions;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.*;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import reactor.core.publisher.Flux;

import java.util.List;

/**
 * Azure OpenAI provider implementation.
 * Uses deployment names instead of model names.
 */
@Slf4j
public class AzureOpenAiProvider implements LlmProvider {

    private final ChatClient chatClient;
    private final ChatModel chatModel;
    private final String deploymentName;

    public AzureOpenAiProvider(ChatModel chatModel, String deploymentName) {
        this.chatModel = chatModel;
        this.chatClient = ChatClient.builder(chatModel).build();
        this.deploymentName = deploymentName;
    }

    @Override
    public String getProviderName() {
        return "AZURE_OPENAI";
    }

    @Override
    public String chat(List<LlmMessage> messages, LlmOptions options) {
        log.debug("[AzureOpenAI] Chat request with deployment={}", deploymentName);
        Prompt prompt = buildPrompt(messages, options);
        return chatClient.prompt(prompt).call().content();
    }

    @Override
    public Flux<String> stream(List<LlmMessage> messages, LlmOptions options) {
        log.debug("[AzureOpenAI] Stream request with deployment={}", deploymentName);
        Prompt prompt = buildPrompt(messages, options);
        return chatClient.prompt(prompt).stream().content();
    }

    @Override
    public int getTokenLimit() {
        return 128_000;
    }

    @Override
    public boolean isHealthy() {
        try {
            chatModel.call(new Prompt(List.of(new UserMessage("ping"))));
            return true;
        } catch (Exception e) {
            log.warn("[AzureOpenAI] Health check failed: {}", e.getMessage());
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

        AzureOpenAiChatOptions chatOptions = AzureOpenAiChatOptions.builder()
                .deploymentName(deploymentName)
                .temperature(options.getTemperature())
                .maxTokens(options.getMaxTokens())
                .build();

        return new Prompt(springMessages, chatOptions);
    }
}
