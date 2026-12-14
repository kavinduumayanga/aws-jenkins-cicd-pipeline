package com.deploypulse.service;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Instant;
import java.util.Optional;

import com.deploypulse.config.DeploymentProperties;
import com.deploypulse.dto.ApplicationInfo;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringBootVersion;
import org.springframework.boot.info.BuildProperties;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class ApplicationInfoService {

    private final ApplicationInfo info;

    public ApplicationInfoService(
        @Value("${spring.application.name}") String applicationName,
        DeploymentProperties properties,
        Optional<BuildProperties> buildProperties
    ) {
        String version = buildProperties.map(BuildProperties::getVersion).orElse("unknown");
        if (StringUtils.hasText(properties.version())) {
            version = properties.version();
        }

        Instant buildTime = properties.buildTime();
        if (buildTime == null) {
            buildTime = buildProperties.map(BuildProperties::getTime).orElse(null);
        }

        info = new ApplicationInfo(
            applicationName,
            version,
            properties.buildNumber(),
            properties.commitHash(),
            properties.environment(),
            properties.platform(),
            buildTime,
            Runtime.version().toString(),
            SpringBootVersion.getVersion(),
            properties.exposeInstanceHostname() ? resolveHostname() : null
        );
    }

    public ApplicationInfo getInfo() {
        return info;
    }

    private String resolveHostname() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException exception) {
            return null;
        }
    }
}
