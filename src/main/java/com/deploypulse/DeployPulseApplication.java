package com.deploypulse;

import java.time.Clock;

import com.deploypulse.config.DeploymentProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.support.SpringBootServletInitializer;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
@EnableConfigurationProperties(DeploymentProperties.class)
public class DeployPulseApplication extends SpringBootServletInitializer {

    public static void main(String[] args) {
        SpringApplication.run(DeployPulseApplication.class, args);
    }

    @Override
    protected SpringApplicationBuilder configure(SpringApplicationBuilder application) {
        return application.sources(DeployPulseApplication.class);
    }

    @Bean
    Clock utcClock() {
        return Clock.systemUTC();
    }
}
