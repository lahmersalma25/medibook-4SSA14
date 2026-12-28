package tn.esprit.medibook.medecins.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.context.annotation.Configuration;

/** Contrat OpenAPI 3 généré depuis le code (approche "code first") : /v3/api-docs et /swagger-ui.html. */
@Configuration
@OpenAPIDefinition(
        info = @Info(title = "MediBook - API Médecins et Disponibilités", version = "1.0.0",
                description = "Profils des praticiens, spécialités et créneaux de consultation. "
                        + "Erreurs au format Problem Details (RFC 9457).",
                contact = @Contact(name = "Équipe MediBook - ESPRIT")),
        servers = @Server(url = "/", description = "Serveur courant (direct ou via l'API Gateway)"),
        security = @SecurityRequirement(name = "bearer-jwt"))
@SecurityScheme(name = "bearer-jwt", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT",
        description = "Access token Keycloak (realm medibook)")
public class OpenApiConfig {
}
