package com.sentryai.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

/**
 * LLM Provider configuration stored in database.
 * Allows admin to add/modify/switch providers at runtime.
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "llm_provider_configs")
public class LlmProviderConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** Provider identifier: OPENAI, AZURE_OPENAI, OLLAMA */
    @Column(nullable = false, unique = true, length = 50)
    private String providerName;

    /** Display label for UI */
    @Column(nullable = false, length = 100)
    private String displayName;

    /** Encrypted API key */
    @Column(columnDefinition = "TEXT")
    private String encryptedApiKey;

    @Column(columnDefinition = "TEXT")
    private String endpointUrl;

    @Column(length = 100)
    private String modelName;

    @Column(length = 100)
    private String deploymentName;

    private Double temperature = 0.7;
    private Integer maxTokens = 4096;

    /** Whether this is the currently active provider */
    @Column(nullable = false)
    private boolean active = false;

    @Column(nullable = false)
    private boolean enabled = true;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;
}
