package com.deploypulse.dto;

import java.time.Instant;

public record RuntimeStatus(
    String status,
    Instant startupTime,
    long uptimeSeconds,
    String formattedUptime,
    Instant timestamp
) {
}
