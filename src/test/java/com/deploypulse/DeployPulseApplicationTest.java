package com.deploypulse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import com.deploypulse.config.DeploymentProperties;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.health.registry.HealthContributorRegistry;
import org.springframework.boot.info.BuildProperties;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class DeployPulseApplicationTest {

    private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private static final JsonMapper JSON = new JsonMapper();
    private static ConfigurableApplicationContext context;

    @BeforeAll
    static void startApplication() {
        context = startWith(Map.of("PORT", "0"));
    }

    @AfterAll
    static void stopApplication() {
        if (context != null) {
            context.close();
        }
    }

    @Test
    void initializesContextAndLoadsConfigurationDefaults() {
        assertTrue(context.isActive());
        DeploymentProperties config = context.getBean(DeploymentProperties.class);
        assertEquals("local", config.buildNumber());
        assertEquals("unknown", config.commitHash());
        assertEquals("local", config.environment());
        assertEquals("local", config.platform());
        assertFalse(config.exposeInstanceHostname());
        assertNotNull(context.getBean(BuildProperties.class).getTime());
    }

    @Test
    void rendersTheThymeleafDashboard() throws IOException, InterruptedException {
        HttpResponse<String> response = get(context, "/");

        assertEquals(200, response.statusCode());
        assertTrue(response.headers().firstValue("content-type").orElseThrow().startsWith("text/html"));
        assertTrue(response.body().contains("<title>DeployPulse | Deployment overview</title>"));
        assertTrue(response.body().contains("data-health-url=\"/actuator/health\""));
        assertTrue(response.body().contains("id=\"theme-toggle\""));
        assertTrue(response.body().contains("Checking health"));

        Map<String, Object> variables = Map.of("PORT", "0", "SERVER_SERVLET_CONTEXT_PATH", "/deploypulse");
        try (ConfigurableApplicationContext namedContext = startWith(variables)) {
            HttpResponse<String> namedDashboard = get(namedContext, "/deploypulse/");

            assertEquals(200, namedDashboard.statusCode());
            for (String path : new String[] {
                "/css/dashboard.css", "/js/theme.js", "/js/dashboard.js", "/images/pulse.svg",
                "/api/info", "/api/status", "/actuator/health"
            }) {
                assertTrue(namedDashboard.body().contains("\"/deploypulse" + path + "\""), path);
            }
        }
    }

    @Test
    void returnsArtifactMetadataWithoutHostnameByDefault() throws IOException, InterruptedException {
        JsonNode info = json(get(context, "/api/info"), 200);
        BuildProperties build = context.getBean(BuildProperties.class);

        assertEquals("DeployPulse", info.required("application").asString());
        assertEquals(build.getVersion(), info.required("version").asString());
        assertEquals("local", info.required("buildNumber").asString());
        assertEquals("unknown", info.required("commitHash").asString());
        assertEquals("local", info.required("environment").asString());
        assertEquals("local", info.required("platform").asString());
        assertEquals(build.getTime(), timestamp(info, "buildTime"));
        assertEquals(Runtime.version().toString(), info.required("javaVersion").asString());
        assertNotNull(info.required("springBootVersion").asString());
        assertFalse(info.has("hostname"));
        assertEquals(9, info.size());
    }

    @Test
    void readsDeploymentOverridesFromEnvironmentVariableNames() throws IOException, InterruptedException {
        Map<String, Object> variables = Map.of(
            "PORT", "0",
            "APP_VERSION", "2.0.0",
            "BUILD_NUMBER", "178",
            "GIT_COMMIT", "c0ffee1",
            "BUILD_TIME", "2025-01-31T15:30:00+05:30",
            "APP_ENV", "staging",
            "APP_PLATFORM", "test-platform",
            "EXPOSE_INSTANCE_HOSTNAME", "true",
            "UNRELATED_SECRET", "test-only-sentinel"
        );

        try (ConfigurableApplicationContext overridden = startWith(variables)) {
            JsonNode info = json(get(overridden, "/api/info"), 200);

            assertEquals("2.0.0", info.required("version").asString());
            assertEquals("178", info.required("buildNumber").asString());
            assertEquals("c0ffee1", info.required("commitHash").asString());
            assertEquals("staging", info.required("environment").asString());
            assertEquals("test-platform", info.required("platform").asString());
            assertEquals("2025-01-31T10:00:00Z", info.required("buildTime").asString());
            assertTrue(overridden.getBean(DeploymentProperties.class).exposeInstanceHostname());
            assertFalse(info.toString().contains("test-only-sentinel"));
        }
    }

    @Test
    void returnsActualRuntimeStatusAndUtcTimestamps() throws IOException, InterruptedException {
        JsonNode status = json(get(context, "/api/status"), 200);
        Instant startup = timestamp(status, "startupTime");
        Instant sampled = timestamp(status, "timestamp");
        long uptime = status.required("uptimeSeconds").asLong();

        assertEquals("RUNNING", status.required("status").asString());
        assertEquals(Instant.ofEpochMilli(context.getStartupDate()), startup);
        assertEquals(Duration.between(startup, sampled).toSeconds(), uptime);
        assertTrue(uptime >= 0);
        assertTrue(status.required("formattedUptime").asString().matches("(\\d+d )?\\d+h \\d{2}m \\d{2}s"));
    }

    @Test
    void exposesHealthStatusWithoutDetailsOrComponents() throws IOException, InterruptedException {
        JsonNode health = json(get(context, "/actuator/health"), 200);

        assertEquals("UP", health.required("status").asString());
        assertEquals(1, health.size());
    }

    @Test
    void returnsServiceUnavailableWhenAHealthContributorIsDown() throws IOException, InterruptedException {
        HealthContributorRegistry registry = context.getBean(HealthContributorRegistry.class);
        HealthIndicator indicator = () -> Health.down().withDetail("private", "test-only").build();
        registry.registerContributor("integrationTest", indicator);

        try {
            JsonNode health = json(get(context, "/actuator/health"), 503);

            assertEquals("DOWN", health.required("status").asString());
            assertEquals(1, health.size());
        } finally {
            registry.unregisterContributor("integrationTest");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "/actuator", "/actuator/env", "/actuator/beans", "/actuator/configprops",
        "/actuator/heapdump", "/actuator/info", "/actuator/metrics", "/actuator/health/diskSpace",
        "/actuator/health/liveness", "/actuator/health/readiness"
    })
    void doesNotExposeOtherManagementRoutes(String path) throws IOException, InterruptedException {
        assertEquals(404, get(context, path).statusCode());
    }

    private static ConfigurableApplicationContext startWith(Map<String, Object> variables) {
        SpringApplication application = new DeployPulseApplication().configure(new SpringApplicationBuilder()).build();
        String sourceName = StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME;
        application.addInitializers(
            ctx -> ctx.getEnvironment().getPropertySources().replace(
                sourceName, new SystemEnvironmentPropertySource(sourceName, variables)
            )
        );
        return application.run("--server.address=127.0.0.1", "--spring.main.banner-mode=off");
    }

    private static HttpResponse<String> get(ConfigurableApplicationContext application, String path)
            throws IOException, InterruptedException {
        int port = ((WebServerApplicationContext) application).getWebServer().getPort();
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
            .timeout(Duration.ofSeconds(5))
            .GET()
            .build();
        return CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static JsonNode json(HttpResponse<String> response, int expectedStatus) {
        assertEquals(expectedStatus, response.statusCode(), response.body());
        assertTrue(response.headers().firstValue("content-type").orElseThrow().contains("json"));
        return JSON.readTree(response.body());
    }

    private static Instant timestamp(JsonNode body, String field) {
        String timestamp = body.required(field).asString();
        assertTrue(timestamp.endsWith("Z"));
        return Instant.parse(timestamp);
    }
}
