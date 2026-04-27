package com.sentryai.controller;

import com.sentryai.llm.LlmProviderFactory;
import com.sentryai.mcp.McpConnector;
import com.sentryai.mcp.McpConnectorRegistry;
import com.sentryai.model.LlmProviderConfig;
import com.sentryai.repository.LlmProviderConfigRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Configuration Controller (Admin only).
 *
 * GET    /api/admin/providers             — list all LLM providers
 * POST   /api/admin/providers             — add/update a provider config
 * PUT    /api/admin/providers/{id}/active — set active provider
 * DELETE /api/admin/providers/{id}        — remove a provider config
 * GET    /api/admin/providers/health      — provider health status
 *
 * GET    /api/admin/connectors            — list MCP connectors
 * GET    /api/admin/connectors/{name}/validate — validate connector
 */
@Slf4j
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class ConfigController {

    private final LlmProviderConfigRepository providerRepo;
    private final LlmProviderFactory providerFactory;
    private final McpConnectorRegistry connectorRegistry;

    // ─── LLM Providers ────────────────────────────────────────────────────

    @GetMapping("/providers")
    public ResponseEntity<List<LlmProviderConfig>> listProviders() {
        return ResponseEntity.ok(providerRepo.findAll());
    }

    @PostMapping("/providers")
    public ResponseEntity<LlmProviderConfig> upsertProvider(
            @Valid @RequestBody ProviderRequest request) {

        LlmProviderConfig config = providerRepo
                .findByProviderName(request.getProviderName())
                .orElse(new LlmProviderConfig());

        config.setProviderName(request.getProviderName());
        config.setDisplayName(request.getDisplayName());
        config.setModelName(request.getModelName());
        config.setDeploymentName(request.getDeploymentName());
        config.setEndpointUrl(request.getEndpointUrl());
        config.setTemperature(request.getTemperature() != null ? request.getTemperature() : 0.7);
        config.setMaxTokens(request.getMaxTokens() != null ? request.getMaxTokens() : 4096);
        config.setEnabled(true);

        // Store API key encrypted (simplified: use AES encryption in production)
        if (request.getApiKey() != null && !request.getApiKey().isBlank()) {
            config.setEncryptedApiKey(maskKey(request.getApiKey()));
        }

        LlmProviderConfig saved = providerRepo.save(config);
        log.info("[Config] Upserted provider: {}", saved.getProviderName());
        return ResponseEntity.ok(saved);
    }

    @PutMapping("/providers/{id}/active")
    public ResponseEntity<Void> setActiveProvider(@PathVariable UUID id) {
        providerRepo.deactivateAll();
        providerRepo.findById(id).ifPresent(config -> {
            config.setActive(true);
            providerRepo.save(config);
            log.info("[Config] Active provider set to: {}", config.getProviderName());
        });
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/providers/{id}")
    public ResponseEntity<Void> deleteProvider(@PathVariable UUID id) {
        providerRepo.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/providers/health")
    public ResponseEntity<Map<String, Boolean>> providerHealth() {
        return ResponseEntity.ok(providerFactory.getProviderHealthStatus());
    }

    // ─── MCP Connectors ───────────────────────────────────────────────────
    private final com.sentryai.repository.McpConnectorConfigRepository connectorRepo;

    @GetMapping("/connectors")
    public ResponseEntity<Collection<ConnectorInfo>> listConnectors() {
        // Combined list: static beans + dynamic from DB
        List<ConnectorInfo> infos = new java.util.ArrayList<>(
            connectorRegistry.getAllConnectors().stream()
                .map(c -> new ConnectorInfo(null, c.getName(), c.getDescription(), c.isEnabled(), "static"))
                .toList()
        );

        connectorRepo.findAll().forEach(c -> {
            infos.add(new ConnectorInfo(c.getId(), c.getName(), c.getDescription(), c.isEnabled(), "dynamic"));
        });

        return ResponseEntity.ok(infos);
    }

    @PostMapping("/connectors")
    public ResponseEntity<com.sentryai.model.McpConnectorConfig> upsertConnector(
            @Valid @RequestBody ConnectorRequest request) {
        
        com.sentryai.model.McpConnectorConfig config = connectorRepo
                .findByName(request.getName())
                .orElse(new com.sentryai.model.McpConnectorConfig());
        
        config.setName(request.getName());
        config.setType(request.getType());
        config.setDescription(request.getDescription());
        config.setConfigJson(request.getConfigJson());
        config.setEnabled(request.getEnabled() != null ? request.getEnabled() : true);
        
        com.sentryai.model.McpConnectorConfig saved = connectorRepo.save(config);
        
        // Trigger registry refresh
        connectorRegistry.refreshDynamicConnectors();
        
        return ResponseEntity.ok(saved);
    }

    @DeleteMapping("/connectors/{id}")
    public ResponseEntity<Void> deleteConnector(@PathVariable UUID id) {
        connectorRepo.deleteById(id);
        connectorRegistry.refreshDynamicConnectors();
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/connectors/{name}/validate")
    public ResponseEntity<Map<String, Object>> validateConnector(@PathVariable String name) {
        return connectorRegistry.getConnector(name)
                .map(c -> ResponseEntity.ok((Map<String, Object>) Map.<String, Object>of(
                        "name", c.getName(),
                        "valid", c.validateConfig(),
                        "enabled", c.isEnabled()
                )))
                .orElse(ResponseEntity.notFound().build());
    }

    // ─── Helpers ──────────────────────────────────────────────────────────

    private String maskKey(String key) {
        // TODO: replace with proper AES-256 encryption in production
        if (key.length() > 8) {
            return key.substring(0, 4) + "****" + key.substring(key.length() - 4);
        }
        return "****";
    }

    // ─── DTOs ─────────────────────────────────────────────────────────────

    @Data
    public static class ProviderRequest {
        @NotBlank private String providerName;
        @NotBlank private String displayName;
        private String apiKey;
        private String endpointUrl;
        private String modelName;
        private String deploymentName;
        private Double temperature;
        private Integer maxTokens;
    }

    @Data
    public static class ConnectorRequest {
        @NotBlank private String name;
        @NotBlank private String type;
        private String description;
        @NotBlank private String configJson;
        private Boolean enabled;
    }

    public record ConnectorInfo(UUID id, String name, String description, boolean enabled, String source) {}
}
