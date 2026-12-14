package com.deploypulse.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

import com.deploypulse.dto.RuntimeStatus;
import org.springframework.boot.availability.ApplicationAvailability;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Service;

@Service
public class RuntimeStatusService {

    private final Instant startupTime;
    private final Clock clock;
    private final ApplicationAvailability availability;

    public RuntimeStatusService(ApplicationContext context, Clock clock, ApplicationAvailability availability) {
        this.startupTime = Instant.ofEpochMilli(context.getStartupDate());
        this.clock = clock;
        this.availability = availability;
    }

    public RuntimeStatus getStatus() {
        Instant now = clock.instant();
        Duration uptime = Duration.between(startupTime, now);
        if (uptime.isNegative()) {
            uptime = Duration.ZERO;
        }
        String status = availability.getReadinessState() == ReadinessState.ACCEPTING_TRAFFIC
            ? "RUNNING" : "NOT_READY";
        return new RuntimeStatus(status, startupTime, uptime.toSeconds(), formatUptime(uptime), now);
    }

    private String formatUptime(Duration uptime) {
        String time = String.format(
            Locale.ROOT, "%dh %02dm %02ds", uptime.toHoursPart(), uptime.toMinutesPart(), uptime.toSecondsPart()
        );
        long days = uptime.toDaysPart();
        return days == 0 ? time : String.format(Locale.ROOT, "%dd %s", days, time);
    }
}
