package tn.esprit.medibook.utilisateurs;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("medibook.keycloak")
public record KeycloakProperties(String url, String realm, String clientApp, String clientAdmin,
                                 String clientAdminSecret) {}
