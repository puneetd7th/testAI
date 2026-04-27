package com.sentryai.config;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.openai.OpenAiEmbeddingModel;
import org.springframework.ai.ollama.OllamaEmbeddingModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

@Configuration
public class AiConfig {

    /**
     * Because we have multiple Spring AI starters (OpenAI, Azure, Ollama) on the classpath,
     * Spring Boot auto-configures multiple EmbeddingModel beans.
     * We dynamically select the Primary one based on the active provider.
     */
    @Bean
    @Primary
    public EmbeddingModel primaryEmbeddingModel(
            ObjectProvider<OpenAiEmbeddingModel> openAiProvider,
            ObjectProvider<OllamaEmbeddingModel> ollamaProvider,
            @Value("${sentryai.active-provider:OPENAI}") String activeProvider) {
        
        if ("OLLAMA".equalsIgnoreCase(activeProvider)) {
            return ollamaProvider.getIfAvailable();
        }
        return openAiProvider.getIfAvailable();
    }
}
