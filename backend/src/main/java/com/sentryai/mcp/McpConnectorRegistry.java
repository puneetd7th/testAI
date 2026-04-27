package com.sentryai.mcp;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Central registry for all MCP connectors.
 * Connectors auto-register via Spring's component scanning.
 * Supports dynamic add/remove at runtime from Config API.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class McpConnectorRegistry {

    private final Map<String, McpConnector> connectors = new ConcurrentHashMap<>();

    /** Spring injects all McpConnector beans */
    private final java.util.List<McpConnector> connectorBeans;
    private final com.sentryai.repository.McpConnectorConfigRepository connectorRepo;

    @PostConstruct
    public void init() {
        // Register static beans
        connectorBeans.forEach(c -> connectors.put(c.getName(), c));
        // Register dynamic ones from DB
        loadDynamicConnectors();
        log.info("Initialized McpConnectorRegistry with {} connectors", connectors.size());
    }

    public void loadDynamicConnectors() {
        connectorRepo.findAll().forEach(config -> {
            if (config.isEnabled()) {
                connectors.put(config.getName(), new DynamicConnector(config));
            } else {
                connectors.remove(config.getName());
            }
        });
    }

    public void refreshDynamicConnectors() {
        loadDynamicConnectors();
    }

    public Optional<McpConnector> getConnector(String name) {
        return Optional.ofNullable(connectors.get(name));
    }

    public Collection<McpConnector> getEnabledConnectors() {
        return connectors.values().stream()
                .filter(McpConnector::isEnabled)
                .toList();
    }

    public Collection<McpConnector> getAllConnectors() {
        return connectors.values();
    }

    /**
     * Internal class to represent a connector loaded from the database.
     */
    @RequiredArgsConstructor
    private static class DynamicConnector implements McpConnector {
        private final com.sentryai.model.McpConnectorConfig config;

        @Override public String getName() { return config.getName(); }
        @Override public String getDescription() { return config.getDescription(); }
        @Override public boolean isEnabled() { return config.isEnabled(); }
        @Override public boolean validateConfig() { return true; }

        @Override
        public McpContext fetchContext(String query, Map<String, String> parameters) {
            // Logic to route to the actual implementation based on config.getType()
            // For now, return a placeholder or delegate if possible
            return McpContext.builder()
                    .source(getName())
                    .success(true)
                    .summary("Dynamic connector " + config.getType())
                    .rawData("Config: " + config.getConfigJson())
                    .build();
        }
    }
}
