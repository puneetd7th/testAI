package com.sentryai.config;

/**
 * Observability config — intentionally minimal.
 * Prometheus / OpenTelemetry are not included in this setup.
 * Basic health checks are available at /actuator/health.
 *
 * To add observability later:
 *   1. Add micrometer-registry-prometheus + otel deps to pom.xml
 *   2. Add @Bean TimedAspect for method-level metrics
 *   3. Expose /actuator/prometheus in application.yml
 */
public class ObservabilityConfig {
    // No-op for simplified setup
}
