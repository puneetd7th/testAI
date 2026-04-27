package com.sentryai;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * SentryAI — Full-Stack AI Chat Application
 * Powered by Spring Boot 3.3 + Spring AI 1.0
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableAsync
@EnableScheduling
public class SentryAiApplication {

    public static void main(String[] args) {
        SpringApplication.run(SentryAiApplication.class, args);
    }
}
