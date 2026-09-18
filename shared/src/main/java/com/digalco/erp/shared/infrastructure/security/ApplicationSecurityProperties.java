package com.digalco.erp.shared.infrastructure.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("erp.security")
public record ApplicationSecurityProperties(String token, String swaggerUsername) {

    public ApplicationSecurityProperties {
        if (swaggerUsername == null || swaggerUsername.isBlank()) {
            swaggerUsername = "docs-viewer";
        }
    }
}
