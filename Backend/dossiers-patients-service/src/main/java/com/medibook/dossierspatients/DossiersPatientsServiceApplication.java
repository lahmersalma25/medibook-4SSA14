package com.medibook.dossierspatients;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
@OpenAPIDefinition(
        info = @Info(
                title = "MediBook - Dossiers Patients Service",
                version = "1.0.0",
                description = "Microservice de gestion des dossiers patients et de l'historique des consultations pour la plateforme MediBook (module AWD - ESPRIT).",
                contact = @Contact(name = "Hiba Ghrandi")
        ),
        servers = @Server(url = "/", description = "Serveur courant (direct ou via l'API Gateway)"),
        security = @SecurityRequirement(name = "keycloak")
)
// Bouton "Authorize" de Swagger : coller un jeton d accès Keycloak
@SecurityScheme(name = "keycloak", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class DossiersPatientsServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(DossiersPatientsServiceApplication.class, args);
    }
}
