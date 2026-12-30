package tn.esprit.medibook.analytique;

import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.*;
import io.swagger.v3.oas.annotations.security.*;
import io.swagger.v3.oas.annotations.servers.Server;
import io.swagger.v3.oas.models.media.*;
import io.swagger.v3.oas.models.responses.ApiResponse;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.*;
import org.springframework.http.ProblemDetail;

/** Documentation OpenAPI, consultable par la Gateway : /analytique-service/v3/api-docs. */
@Configuration
@OpenAPIDefinition(info = @Info(title = "MediBook - Analytique Service", version = "1.0.0",
        description = "Microservice partagé : indicateurs et aide à la décision de la plateforme MediBook (module AWD - ESPRIT).",
        contact = @Contact(name = "Équipe MediBook")),
        servers = @Server(url = "/", description = "Serveur courant (via l'API Gateway)"),
        security = @SecurityRequirement(name = "jwt"))
@SecurityScheme(name = "jwt", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
class OpenApiConfig {

    /** Codes communs à toutes les méthodes ; les erreurs ont un corps Problem Details (RFC 9457). */
    @Bean OpenApiCustomizer codesCommuns() {
        return api -> {
            ModelConverters.getInstance().read(ProblemDetail.class).forEach(api.getComponents()::addSchemas);
            api.getPaths().values().forEach(chemin -> chemin.readOperations().forEach(operation -> {
                var reponses = operation.getResponses();
                reponses.addApiResponse("401", new ApiResponse().description("Jeton absent, expiré ou invalide"));
                reponses.addApiResponse("403", new ApiResponse().description("Rôle ADMIN requis"));
                reponses.addApiResponse("400", new ApiResponse().description("Période hors de 1 à 365 jours"));
                reponses.forEach((code, reponse) -> {
                    if (code.startsWith("2")) {
                        if (reponse.getContent() != null && reponse.getContent().containsKey("*/*"))
                            reponse.getContent().addMediaType("application/json", reponse.getContent().remove("*/*"));
                    } else if (!code.equals("401")) {
                        reponse.setContent(new Content().addMediaType("application/problem+json",
                                new MediaType().schema(new Schema<>().$ref("#/components/schemas/ProblemDetail"))));
                    }
                });
            }));
        };
    }
}
