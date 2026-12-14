package com.deploypulse.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Instant;
import java.util.Optional;
import java.util.Properties;

import com.deploypulse.config.DeploymentProperties;
import com.deploypulse.dto.ApplicationInfo;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.boot.SpringBootVersion;
import org.springframework.boot.info.BuildProperties;

class ApplicationInfoServiceTest {

    private static final Instant ARTIFACT_TIME = Instant.parse("2025-01-30T12:45:00Z");

    @Test
    void usesGeneratedBuildMetadataWhenOverridesAreBlank() {
        DeploymentProperties config = new DeploymentProperties(" ", "local", "unknown", null, "local", "local", false);

        ApplicationInfo info = new ApplicationInfoService("DeployPulse", config, buildProperties()).getInfo();

        assertEquals("DeployPulse", info.application());
        assertEquals("1.0.0", info.version());
        assertEquals(ARTIFACT_TIME, info.buildTime());
        assertEquals(Runtime.version().toString(), info.javaVersion());
        assertEquals(SpringBootVersion.getVersion(), info.springBootVersion());
        assertNull(info.hostname());
    }

    @Test
    void prefersConfiguredVersionAndBuildTimeAndIncludesAnEnabledHostname() throws UnknownHostException {
        Instant overrideTime = Instant.parse("2025-02-01T00:00:00Z");
        DeploymentProperties config = new DeploymentProperties(
            "1.2.3", "42", "abc123", overrideTime, "staging", "container", true
        );
        InetAddress address = mock(InetAddress.class);
        when(address.getHostName()).thenReturn("test-instance");

        try (MockedStatic<InetAddress> network = mockStatic(InetAddress.class)) {
            network.when(InetAddress::getLocalHost).thenReturn(address);
            ApplicationInfo info = new ApplicationInfoService("DeployPulse", config, buildProperties()).getInfo();

            assertEquals("1.2.3", info.version());
            assertEquals("42", info.buildNumber());
            assertEquals("abc123", info.commitHash());
            assertEquals("staging", info.environment());
            assertEquals("container", info.platform());
            assertEquals(overrideTime, info.buildTime());
            assertEquals("test-instance", info.hostname());
        }
    }

    @Test
    void leavesBuildTimeUnknownWhenBuildInfoIsMissing() {
        DeploymentProperties config = new DeploymentProperties(null, "local", "unknown", null, "local", "local", false);

        ApplicationInfo info = new ApplicationInfoService("DeployPulse", config, Optional.empty()).getInfo();

        assertEquals("unknown", info.version());
        assertNull(info.buildTime());
        assertNull(info.hostname());
    }

    @Test
    void omitsAnEnabledHostnameWhenHostResolutionFails() {
        DeploymentProperties config = new DeploymentProperties("", "local", "unknown", null, "local", "local", true);

        try (MockedStatic<InetAddress> network = mockStatic(InetAddress.class)) {
            network.when(InetAddress::getLocalHost).thenThrow(new UnknownHostException("test lookup failure"));
            assertNull(new ApplicationInfoService("DeployPulse", config, buildProperties()).getInfo().hostname());
        }
    }

    private Optional<BuildProperties> buildProperties() {
        Properties properties = new Properties();
        properties.setProperty("version", "1.0.0");
        properties.setProperty("time", ARTIFACT_TIME.toString());
        return Optional.of(new BuildProperties(properties));
    }
}
