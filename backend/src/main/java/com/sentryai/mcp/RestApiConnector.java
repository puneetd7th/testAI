package com.sentryai.mcp;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.Map;

/**
 * Generic REST API MCP Connector.
 * Calls any configured HTTP endpoint and injects response as context.
 * Supports Bearer token, Basic Auth, and API Key header auth.
 */
@Slf4j
@Component
public class RestApiConnector implements McpConnector {

    private final WebClient webClient;
    private final boolean enabled;
    private final int timeoutSeconds;

    public RestApiConnector(
            @Value("${sentryai.mcp.rest-api.enabled:true}") boolean enabled,
            @Value("${sentryai.mcp.rest-api.timeout-seconds:10}") int timeoutSeconds) {
        this.enabled = enabled;
        this.timeoutSeconds = timeoutSeconds;
        this.webClient = WebClient.builder()
                .codecs(c -> c.defaultCodecs().maxInMemorySize(2 * 1024 * 1024))
                .build();
    }

    @Override
    public String getName() { return "rest-api"; }

    @Override
    public String getDescription() {
        return "Calls an external REST API endpoint and returns the response as context. " +
               "Use when the user needs data from an external service like JIRA, GitHub, or a custom API.";
    }

    @Override
    public boolean isEnabled() { return enabled; }

    @Override
    public McpContext fetchContext(String query, Map<String, String> parameters) {
        if (!enabled) return McpContext.error(getName(), "REST API connector is disabled");

        String url = parameters.get("url");
        if (url == null || url.isBlank()) {
            return McpContext.error(getName(), "Parameter 'url' is required");
        }

        String method = parameters.getOrDefault("method", "GET").toUpperCase();
        String authType = parameters.getOrDefault("auth_type", "NONE");
        String authValue = parameters.getOrDefault("auth_value", "");
        String body = parameters.getOrDefault("body", "");
        String contentType = parameters.getOrDefault("content_type", MediaType.APPLICATION_JSON_VALUE);

        log.info("[REST-API] {} {}", method, url);

        try {
            WebClient.RequestHeadersSpec<?> requestSpec = buildRequest(method, url, body, contentType);

            // Apply auth
            if ("BEARER".equalsIgnoreCase(authType)) {
                requestSpec = requestSpec.header(HttpHeaders.AUTHORIZATION, "Bearer " + authValue);
            } else if ("API_KEY".equalsIgnoreCase(authType)) {
                String headerName = parameters.getOrDefault("api_key_header", "X-API-Key");
                requestSpec = requestSpec.header(headerName, authValue);
            }

            String responseBody = requestSpec
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .block();

            return McpContext.builder()
                    .source(getName())
                    .success(true)
                    .summary(String.format("REST API response from %s", url))
                    .rawData(responseBody)
                    .metadata(Map.of("url", url, "method", method))
                    .build();

        } catch (Exception e) {
            log.error("[REST-API] Request failed", e);
            return McpContext.error(getName(), "HTTP request failed: " + e.getMessage());
        }
    }

    @Override
    public boolean validateConfig() { return true; }

    @SuppressWarnings("unchecked")
    private WebClient.RequestHeadersSpec<?> buildRequest(
            String method, String url, String body, String contentType) {
        return switch (method) {
            case "POST" -> webClient.post().uri(url)
                    .contentType(MediaType.parseMediaType(contentType))
                    .bodyValue(body);
            case "PUT" -> webClient.put().uri(url)
                    .contentType(MediaType.parseMediaType(contentType))
                    .bodyValue(body);
            case "DELETE" -> webClient.delete().uri(url);
            default -> webClient.get().uri(url);
        };
    }
}
