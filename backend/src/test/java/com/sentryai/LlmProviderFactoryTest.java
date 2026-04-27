package com.sentryai.llm;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.sentryai.repository.LlmProviderConfigRepository;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LlmProviderFactoryTest {

    @Mock LlmProviderConfigRepository configRepo;
    @Mock org.springframework.ai.openai.OpenAiChatModel openAiModel;
    @Mock org.springframework.ai.azure.openai.AzureOpenAiChatModel azureModel;
    @Mock org.springframework.ai.ollama.OllamaChatModel ollamaModel;

    @InjectMocks LlmProviderFactory factory;

    @Test
    void returnsOpenAiByDefault() {
        when(configRepo.findActiveProvider()).thenReturn(Optional.empty());
        factory.initProviders();
        LlmProvider provider = factory.getProvider();
        assertThat(provider.getProviderName()).isEqualTo("OPENAI");
    }

    @Test
    void returnsOverrideProvider() {
        factory.initProviders();
        LlmProvider provider = factory.getProvider("OLLAMA");
        assertThat(provider.getProviderName()).isEqualTo("OLLAMA");
    }
}
