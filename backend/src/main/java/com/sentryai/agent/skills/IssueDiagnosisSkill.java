package com.sentryai.agent.skills;

import com.sentryai.agent.AgentSkill;
import com.sentryai.agent.SkillResult;
import com.sentryai.mcp.DatabaseConnector;
import com.sentryai.mcp.McpContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * User Issue Diagnosis Skill.
 * Looks up user session data, recent activity, and error history
 * to diagnose and explain user-reported issues.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IssueDiagnosisSkill implements AgentSkill {

    private final DatabaseConnector databaseConnector;

    @Override
    public String getName() { return "issue_diagnosis"; }

    @Override
    public String getDescription() {
        return "Diagnoses user-reported issues by fetching their session history, " +
               "recent activity, and error records from the database. " +
               "Use when investigating specific user complaints or support tickets.";
    }

    @Override
    public String getParameterSchema() {
        return """
               {
                 "type": "object",
                 "properties": {
                   "user_id": {
                     "type": "string",
                     "description": "The user ID or email to investigate"
                   },
                   "issue_description": {
                     "type": "string",
                     "description": "Brief description of the issue being investigated"
                   },
                   "lookback_hours": {
                     "type": "integer",
                     "description": "How many hours back to look for activity (default: 24)",
                     "default": 24
                   }
                 },
                 "required": ["user_id", "issue_description"]
               }
               """;
    }

    @Override
    public SkillResult execute(Map<String, Object> context) {
        String userId = (String) context.getOrDefault("user_id", "");
        String issue = (String) context.getOrDefault("issue_description", "");
        int lookbackHours = ((Number) context.getOrDefault("lookback_hours", 24)).intValue();

        log.info("[IssueDiagnosisSkill] Diagnosing user={}, issue='{}'", userId, issue);

        if (userId.isBlank()) {
            return SkillResult.failure(getName(), "user_id is required");
        }

        StringBuilder diagnosis = new StringBuilder();

        // Fetch session data
        Map<String, String> sessionParams = new HashMap<>();
        sessionParams.put("sql",
                "SELECT id, created_at, updated_at, message_count " +
                "FROM chat_sessions WHERE user_id = '" + userId.replaceAll("[^a-zA-Z0-9@._-]", "") + "' " +
                "AND created_at > NOW() - INTERVAL '" + lookbackHours + " hours' " +
                "ORDER BY created_at DESC");

        McpContext sessionCtx = databaseConnector.fetchContext("user sessions", sessionParams);
        if (sessionCtx.isSuccess()) {
            diagnosis.append("=== Recent Sessions ===\n").append(sessionCtx.getRawData()).append("\n");
        }

        // Build summary
        String summary = String.format("""
                Issue Diagnosis for User: %s
                Issue: %s
                Lookback: %d hours
                
                %s
                
                Diagnostic Summary:
                - Check for unusual session patterns
                - Look for repeated failed interactions
                - Correlate with error logs if available
                """, userId, issue, lookbackHours, diagnosis);

        return SkillResult.success(getName(), summary,
                Map.of("user_id", userId, "issue", issue, "lookback_hours", lookbackHours));
    }
}
