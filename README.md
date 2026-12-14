# DeployPulse

Real-time visibility into application health and deployments.

DeployPulse is the application for the **End-to-End CI/CD Pipeline on AWS with Jenkins** portfolio project. It displays the release metadata, uptime, and health of the instance serving the dashboard. Its executable WAR runs locally with embedded Tomcat and can also be deployed to an external Tomcat server.

## Features

- A responsive Thymeleaf dashboard with dark and light themes and a saved theme preference.
- Release metadata from the Maven artifact, with environment-variable overrides for later CI and deployment stages.
- Live Spring Boot health and application readiness, refreshed every five seconds. Endpoint failures clear live status indicators, mark retained values as stale, and trigger automatic retries.
- An opt-in instance hostname and a public Actuator response limited to aggregate health status.

## Stack and architecture

Java 17, Spring Boot 4.2.0, Spring MVC, Apache Tomcat 11, Thymeleaf, HTML5, CSS3, vanilla JavaScript, Maven 3.9.16 via Maven Wrapper, Spring Boot Actuator, JUnit 5, Mockito, Checkstyle, and JaCoCo. Dashboard assets are served by the application.

Spring MVC serves the Thymeleaf page and two JSON endpoints. Thin controllers delegate to services that read typed deployment configuration, Maven build information, or Spring Boot readiness. Immutable Java records define the API responses. Spring Boot Actuator aggregates registered health indicators independently of the application metadata and runtime endpoints.

## Prerequisites and local development

Use JDK 17 with `JAVA_HOME` pointing to the JDK. The Maven Wrapper downloads its pinned Maven distribution and build dependencies on the first run.

```bash
java -version
./mvnw --version
./mvnw spring-boot:run
```

Open [http://localhost:8080](http://localhost:8080/). On Windows, use `mvnw.cmd` in place of `./mvnw`.

## Build and verification

```bash
./mvnw clean compile
./mvnw test
./mvnw checkstyle:check
./mvnw clean package
./mvnw clean verify
./mvnw checkstyle:checkstyle
java -jar target/deploypulse-1.0.0.war
```

`clean verify` compiles the project, runs unit and HTTP integration tests, packages the executable WAR, validates Checkstyle, and generates JaCoCo reports. The integration tests start embedded Tomcat on ephemeral ports. They check the default configuration, environment overrides, dashboard URLs at the root and under a named context, JSON responses, an unhealthy response, and restricted management access. Unit tests use a fixed clock for uptime calculations.

`checkstyle:checkstyle` generates `target/site/checkstyle.html` and `target/checkstyle-result.xml`. `checkstyle:check` exits with an error if the project violates `checkstyle.xml`. The check covers main and test Java sources.

`clean verify` generates the coverage reports below.

- `target/site/jacoco/index.html` for HTML coverage by package and class
- `target/site/jacoco/jacoco.xml` for future SonarQube import

## External Tomcat

Deploy to **Apache Tomcat 11.0.x** running on Java 17. Spring Boot 4.2.0 requires Jakarta Servlet 6.1 or later, and Tomcat 11.0.x implements Servlet 6.1. [Spring Boot system requirements](https://docs.spring.io/spring-boot/system-requirements.html) · [Apache Tomcat compatibility](https://tomcat.apache.org/whichversion.html)

Place `target/deploypulse-1.0.0.war` in the Tomcat host's application directory, normally `$CATALINA_BASE/webapps`, with the name `ROOT.war` to serve DeployPulse at `/`. A file named `deploypulse.war` serves it under `/deploypulse`. Thymeleaf prefixes the dashboard's asset and API URLs with the assigned context path.

The external Tomcat HTTP connector in `$CATALINA_BASE/conf/server.xml` controls the listening port. The `PORT` application variable applies when running with embedded Tomcat through Maven or `java -jar`.

## HTTP endpoints

| Method | Path | Response |
| --- | --- | --- |
| GET | `/` | Deployment dashboard |
| GET | `/api/info` | `application`, `version`, `buildNumber`, `commitHash`, `environment`, `platform`, `buildTime`, `javaVersion`, `springBootVersion`, and optional `hostname` |
| GET | `/api/status` | `status`, `startupTime`, `uptimeSeconds`, `formattedUptime`, and `timestamp` |
| GET | `/actuator/health` | Aggregate health from Spring Boot Actuator. `UP` returns HTTP 200. `DOWN` and `OUT_OF_SERVICE` return HTTP 503. |

API timestamps are UTC ISO 8601. `buildTime` is `null` when build information is missing. Runtime status reflects whether Spring Boot is accepting traffic, and uptime is measured from application context startup. The dashboard displays timestamps in UTC and updates “Last successful refresh” when all three endpoints return valid data, including a readable unhealthy response.

## Configuration

With no environment variables set, embedded Tomcat starts on port 8080 and DeployPulse uses local deployment metadata. Export variables in the shell before launching the application or external Tomcat.

| Variable | Default | Meaning |
| --- | --- | --- |
| `APP_VERSION` | Maven artifact version | Release version override |
| `BUILD_NUMBER` | `local` | CI build identifier, including the Jenkins build number when supplied |
| `GIT_COMMIT` | `unknown` | Source commit identifier |
| `BUILD_TIME` | Maven build timestamp | Optional ISO 8601 build time override with a UTC designator or offset |
| `APP_ENV` | `local` | Deployment environment label |
| `APP_PLATFORM` | `local` | Deployment platform label |
| `PORT` | `8080` | Embedded Tomcat port when launched with Maven or `java -jar` |
| `EXPOSE_INSTANCE_HOSTNAME` | `false` | Include the hostname when enabled and resolvable |

For example, after packaging the application:

```bash
APP_ENV=staging BUILD_NUMBER=42 GIT_COMMIT="$(git rev-parse --short HEAD)" \
  java -jar target/deploypulse-1.0.0.war
```

The Maven build generates `META-INF/build-info.properties` with the artifact version and build timestamp. Builds launched directly from an IDE without generated build information report an unknown version and a null build timestamp unless overrides are supplied. Values in the metadata table are public to dashboard viewers.

## Directory structure

```text
.
├── .mvn/wrapper/maven-wrapper.properties
├── mvnw / mvnw.cmd
├── pom.xml
├── checkstyle.xml
├── src
│   ├── main
│   │   ├── java/com/deploypulse
│   │   │   ├── DeployPulseApplication.java
│   │   │   ├── config/
│   │   │   ├── controller/
│   │   │   ├── dto/
│   │   │   └── service/
│   │   └── resources
│   │       ├── application.yml
│   │       ├── static/{css,images,js}/
│   │       └── templates/index.html
│   ├── site/site.xml
│   └── test/java/com/deploypulse/
├── README.md
└── LICENSE
```

## Implementation status

The application, dashboard, REST API, and local Maven quality checks are implemented. Jenkins pipeline integration, Docker containerization, Amazon ECR publishing, Amazon ECS deployment, and GitHub Webhook integration are planned future stages.

## License

DeployPulse is distributed under the [MIT License](LICENSE).
