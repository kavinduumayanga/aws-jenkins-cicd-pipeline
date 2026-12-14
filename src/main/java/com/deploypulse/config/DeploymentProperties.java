package com.deploypulse.config;

import java.time.Instant;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("deploypulse")
public record DeploymentProperties(
    String version,
    String buildNumber,
    String commitHash,
    Instant buildTime,
    String environment,
    String platform,
    boolean exposeInstanceHostname
) {
}
