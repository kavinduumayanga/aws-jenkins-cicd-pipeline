package com.deploypulse.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import com.deploypulse.dto.RuntimeStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.availability.ApplicationAvailability;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.context.ApplicationContext;

@ExtendWith(MockitoExtension.class)
class RuntimeStatusServiceTest {

    private static final Instant START = Instant.parse("2025-01-30T12:45:00Z");

    @Mock
    private ApplicationContext context;

    @Mock
    private ApplicationAvailability availability;

    @BeforeEach
    void setStartupTime() {
        when(context.getStartupDate()).thenReturn(START.toEpochMilli());
    }

    @ParameterizedTest
    @CsvSource({
        "0, 0h 00m 00s",
        "59, 0h 00m 59s",
        "3601, 1h 00m 01s",
        "90061, 1d 1h 01m 01s",
        "172800, 2d 0h 00m 00s"
    })
    void calculatesAndFormatsElapsedTime(long seconds, String expected) {
        when(availability.getReadinessState()).thenReturn(ReadinessState.ACCEPTING_TRAFFIC);
        Instant now = START.plusSeconds(seconds);
        Clock clock = Clock.fixed(now, ZoneOffset.UTC);

        RuntimeStatus status = new RuntimeStatusService(context, clock, availability).getStatus();

        assertEquals("RUNNING", status.status());
        assertEquals(START, status.startupTime());
        assertEquals(now, status.timestamp());
        assertEquals(seconds, status.uptimeSeconds());
        assertEquals(expected, status.formattedUptime());
    }

    @Test
    void clampsUptimeToZeroWhenTheClockMovesBeforeStartup() {
        when(availability.getReadinessState()).thenReturn(ReadinessState.ACCEPTING_TRAFFIC);
        Clock clock = Clock.fixed(START.minusSeconds(60), ZoneOffset.UTC);

        RuntimeStatus status = new RuntimeStatusService(context, clock, availability).getStatus();

        assertEquals(0, status.uptimeSeconds());
        assertEquals("0h 00m 00s", status.formattedUptime());
    }

    @Test
    void reflectsApplicationReadiness() {
        when(availability.getReadinessState()).thenReturn(ReadinessState.REFUSING_TRAFFIC);
        Clock clock = Clock.fixed(START.plusSeconds(1), ZoneOffset.UTC);

        assertEquals("NOT_READY", new RuntimeStatusService(context, clock, availability).getStatus().status());
    }
}
