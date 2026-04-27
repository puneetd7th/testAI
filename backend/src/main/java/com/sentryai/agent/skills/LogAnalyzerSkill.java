package com.sentryai.agent.skills;

import com.sentryai.agent.AgentSkill;
import com.sentryai.agent.SkillResult;
import com.sentryai.mcp.McpConnectorRegistry;
import com.sentryai.mcp.McpContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * Log Analyzer Skill.
 * Fetches logs from Splunk (or other log connectors) and performs
 * structured analysis: error detection, pattern extraction, root cause hints.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LogAnalyzerSkill implements AgentSkill {

    private final McpConnectorRegistry connectorRegistry;

    @Override
    public String getName() { return "log_analyzer"; }

    @Override
    public String getDescription() {
        return "Analyzes application logs to identify errors, warnings, patterns, and potential root causes. " +
               "Accepts a search query and optional time_range (e.g., -1h, -24h). " +
               "Use when the user asks about errors, exceptions, crashes, or system issues.";
    }

    @Override
    public String getParameterSchema() {
        return """
               {
                 "type": "object",
                 "properties": {
                   "query": {
                     "type": "string",
                     "description": "What to search for in logs (e.g., 'NullPointerException', 'payment service errors')"
                   },
                   "time_range": {
                     "type": "string",
                     "description": "Time range for log search (e.g., -1h, -6h, -24h)",
                     "default": "-1h"
                   },
                   "severity": {
                     "type": "string",
                     "enum": ["ERROR", "WARN", "INFO", "DEBUG"],
                     "description": "Log severity level to filter"
                   }
                 },
                 "required": ["query"]
               }
               """;
    }

    @Override
    public SkillResult execute(Map<String, Object> context) {
        String query = (String) context.getOrDefault("query", "error");
        String timeRange = (String) context.getOrDefault("time_range", "-1h");
        String severity = (String) context.getOrDefault("severity", "ERROR");

        log.info("[LogAnalyzerSkill] Analyzing logs: query='{}', timeRange='{}', severity='{}'",
                query, timeRange, severity);

        Map<String, String> params = new HashMap<>();
        params.put("time_range", timeRange);
        params.put("severity", severity);

        return connectorRegistry.getConnector("splunk")
                .map(splunk -> {
                    if (!splunk.isEnabled()) {
                        return SkillResult.failure(getName(), "Splunk connector is disabled");
                    }
                    McpContext ctx = splunk.fetchContext(query + " " + severity, params);
                    if (!ctx.isSuccess()) {
                        return SkillResult.failure(getName(), ctx.getErrorMessage());
                    }
                    String analysis = buildAnalysis(ctx, query, severity);
                    return SkillResult.success(getName(), analysis,
                            Map.of("source", "splunk", "time_range", timeRange, "query", query));
                })
                .orElse(SkillResult.failure(getName(), "Splunk connector not registered"));
    }

    private String buildAnalysis(McpContext ctx, String query, String severity) {
        return String.format("""
                Log Analysis Results
                ====================
                Query: %s | Severity: %s
                Source: %s
                
                Summary: %s
                
                Raw Logs:
                %s
                
                Analysis:
                - Review the above logs for error patterns
                - Correlate timestamps to identify cascading failures
                - Check stack traces for root cause indicators
                """,
                query, severity, ctx.getSource(),
                ctx.getSummary(), ctx.getRawData());
    }
}
