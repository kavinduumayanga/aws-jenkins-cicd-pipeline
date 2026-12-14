package com.deploypulse;

import java.time.Clock;

import com.deploypulse.config.DeploymentProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
@EnableConfigurationProperties(DeploymentProperties.class)
public class DeployPulseApplication {

    public static void main(String[] args) {
        SpringApplication.run(DeployPulseApplication.class, args);
    }

    @Bean
    Clock utcClock() {
        return Clock.systemUTC();
    }
}
