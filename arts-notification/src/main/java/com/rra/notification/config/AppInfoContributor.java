package com.rra.notification.config;

import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.info.Info;
import org.springframework.boot.actuate.info.InfoContributor;
import org.springframework.stereotype.Component;

@Component
public class AppInfoContributor implements InfoContributor {

    @Value("${spring.application.name:unknown}")
    private String applicationName;

    @Value("${logging.app.env:local}")
    private String environment;

    @Value("${info.app.version:0.0.0}")
    private String version;

    @Value("${server.port:0}")
    private String port;

    @Override
    public void contribute(Info.Builder builder) {
        Map<String, Object> app = new HashMap<>();
        app.put("name", applicationName);
        app.put("version", version);
        app.put("environment", environment);
        app.put("port", port);
        builder.withDetail("app", app);
    }
}