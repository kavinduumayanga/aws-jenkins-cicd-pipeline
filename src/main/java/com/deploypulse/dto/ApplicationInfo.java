package com.deploypulse.dto;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonInclude;

public record ApplicationInfo(
    String application,
    String version,
    String buildNumber,
    String commitHash,
    String environment,
    String platform,
    Instant buildTime,
    String javaVersion,
    String springBootVersion,
    @JsonInclude(JsonInclude.Include.NON_NULL) String hostname
) {
}
