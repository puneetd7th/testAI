package com.sentryai.mcp;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * Database MCP Connector.
 * Executes read-only SQL queries to fetch structured data as context.
 * Supports schema introspection for safe, LLM-guided queries.
 */
@Slf4j
@Component
public class DatabaseConnector implements McpConnector {

    private final JdbcTemplate jdbcTemplate;
    private final boolean enabled;
    private final int maxRows;

    public DatabaseConnector(
            JdbcTemplate jdbcTemplate,
            @Value("${sentryai.mcp.database.enabled:true}") boolean enabled,
            @Value("${sentryai.mcp.database.max-rows:100}") int maxRows) {
        this.jdbcTemplate = jdbcTemplate;
        this.enabled = enabled;
        this.maxRows = maxRows;
    }

    @Override
    public String getName() { return "database"; }

    @Override
    public String getDescription() {
        return "Queries the application database for structured data. " +
               "Use when the user asks about users, sessions, configurations, or application data.";
    }

    @Override
    public boolean isEnabled() { return enabled; }

    @Override
    public McpContext fetchContext(String query, Map<String, String> parameters) {
        if (!enabled) return McpContext.error(getName(), "Database connector is disabled");

        String sqlQuery = parameters.get("sql");
        if (sqlQuery == null || sqlQuery.isBlank()) {
            return McpContext.error(getName(), "No SQL query provided in parameters");
        }

        // Safety: only allow SELECT statements
        if (!sqlQuery.trim().toUpperCase().startsWith("SELECT")) {
            return McpContext.error(getName(), "Only SELECT queries are permitted");
        }

        log.info("[DB] Executing query: {}", sqlQuery);
        try {
            String limitedQuery = sqlQuery + " LIMIT " + maxRows;
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(limitedQuery);

            String summary = String.format("Database query returned %d row(s)", rows.size());
            String rawData = formatRows(rows);

            return McpContext.builder()
                    .source(getName())
                    .success(true)
                    .summary(summary)
                    .rawData(rawData)
                    .records(rows)
                    .metadata(Map.of("row_count", rows.size(), "query", sqlQuery))
                    .build();
        } catch (Exception e) {
            log.error("[DB] Query failed", e);
            return McpContext.error(getName(), "Query failed: " + e.getMessage());
        }
    }

    @Override
    public boolean validateConfig() {
        try {
            jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private String formatRows(List<Map<String, Object>> rows) {
        if (rows.isEmpty()) return "No rows returned";
        StringBuilder sb = new StringBuilder();
        // Header
        rows.get(0).keySet().forEach(k -> sb.append(k).append("\t"));
        sb.append("\n").append("-".repeat(60)).append("\n");
        // Data
        rows.forEach(row -> {
            row.values().forEach(v -> sb.append(v).append("\t"));
            sb.append("\n");
        });
        return sb.toString();
    }
}
