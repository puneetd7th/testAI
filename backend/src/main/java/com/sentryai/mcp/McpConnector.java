package com.sentryai.mcp;

import java.util.Map;

/**
 * Model Context Protocol (MCP) Connector interface.
 *
 * <p>Each connector fetches external context (logs, DB records, API data)
 * and enriches prompts with structured information before passing to LLM.
 *
 * <p>Connectors are registered in McpConnectorRegistry and invoked
 * by the AgentOrchestrator based on tool-calling decisions.
 */
public interface McpConnector {

    /**
     * Unique identifier for this connector (e.g., "splunk", "postgres", "jira-api")
     */
    String getName();

    /**
     * Human-readable description used by the agent to decide when to invoke this connector.
     */
    String getDescription();

    /**
     * Whether this connector is currently enabled.
     */
    boolean isEnabled();

    /**
     * Fetch context from the external system based on the query.
     *
     * @param query      natural language or structured query
     * @param parameters optional key-value parameters (e.g., time range, filter)
     * @return           McpContext containing raw data and structured metadata
     */
    McpContext fetchContext(String query, Map<String, String> parameters);

    /**
     * Validate that the connector's configuration (credentials, URL) is valid.
     */
    boolean validateConfig();
}
