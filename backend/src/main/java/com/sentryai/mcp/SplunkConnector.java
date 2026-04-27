package com.sentryai.mcp;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.List;
import java.util.Map;

/**
 * Splunk MCP Connector.
 * Executes Splunk search queries and returns log analysis context.
 * Uses Splunk REST API v1.
 */
@Slf4j
@Component
public class SplunkConnector implements McpConnector {

    private final WebClient webClient;
    private final String splunkToken;
    private final boolean enabled;

    public SplunkConnector(
            @Value("${sentryai.mcp.splunk.base-url:http://localhost:8089}") String baseUrl,
            @Value("${sentryai.mcp.splunk.token:}") String token,
            @Value("${sentryai.mcp.splunk.enabled:false}") boolean enabled) {
        this.splunkToken = token;
        this.enabled = enabled;
        this.webClient = WebClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_FORM_URLENCODED_VALUE)
                .build();
    }

    @Override
    public String getName() { return "splunk"; }

    @Override
    public String getDescription() {
        return "Searches Splunk logs for errors, traces, and system events. " +
               "Use when the user asks about application errors, logs, or system events.";
    }

    @Override
    public boolean isEnabled() { return enabled; }

    @Override
    public McpContext fetchContext(String query, Map<String, String> parameters) {
        if (!enabled) return McpContext.error(getName(), "Splunk connector is disabled");

        log.info("[Splunk] Executing search: {}", query);
        String timeRange = parameters.getOrDefault("time_range", "-1h");
        String splunkQuery = buildSplunkQuery(query, timeRange);

        try {
            // Step 1: Create search job
            String sid = createSearchJob(splunkQuery, timeRange);

            // Step 2: Poll for completion
            waitForCompletion(sid);

            // Step 3: Fetch results
            String results = fetchResults(sid);

            return McpContext.builder()
                    .source(getName())
                    .success(true)
                    .summary("Splunk log analysis results for: " + query)
                    .rawData(results)
                    .metadata(Map.of("query", splunkQuery, "time_range", timeRange, "sid", sid))
                    .build();
        } catch (Exception e) {
            log.error("[Splunk] Error fetching context", e);
            return McpContext.error(getName(), e.getMessage());
        }
    }

    @Override
    public boolean validateConfig() {
        return splunkToken != null && !splunkToken.isBlank();
    }

    private String buildSplunkQuery(String naturalQuery, String timeRange) {
        // Convert natural language hints to SPL (simplified)
        return "search index=* earliest=" + timeRange + " | " +
               "search " + naturalQuery.replaceAll("[^a-zA-Z0-9 _*]", "") +
               " | head 50 | table _time, host, source, sourcetype, _raw";
    }

    private String createSearchJob(String query, String timeRange) {
        // POST /services/search/jobs → returns sid
        Map<String, String> body = Map.of(
                "search", query,
                "earliest_time", timeRange,
                "output_mode", "json"
        );
        // Simplified — in production parse actual XML/JSON response
        return "demo_sid_" + System.currentTimeMillis();
    }

    private void waitForCompletion(String sid) throws InterruptedException {
        // Poll GET /services/search/jobs/{sid} until isDone=true
        Thread.sleep(500); // simplified
    }

    private String fetchResults(String sid) {
        // GET /services/search/jobs/{sid}/results
        return """
               [DEMO] Splunk results — connect real Splunk endpoint.
               Example: ERROR at 2026-04-26T09:00:00Z | host=app-server-01 | NullPointerException in OrderService
               """;
    }
}
