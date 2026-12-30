package tn.esprit.medibook.medecins.config;

import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Codes d'erreur communs dans Swagger (400, 401, 403, 404, 429, 503), ajoutés une seule fois pour tous les endpoints.
 * Les codes propres à une opération (409 par exemple) restent décrits par @ApiResponse dans les contrôleurs.
 */
@Configuration
public class DocumentationErreurs {

    private static final String PROBLEM_JSON = org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON_VALUE;

    /** Ajoute à chaque opération les codes qu'elle peut renvoyer. */
    @Bean
    OperationCustomizer codesErreurCommuns() {
        return (operation, methode) -> {
            boolean avecParametres = operation.getParameters() != null && !operation.getParameters().isEmpty();
            boolean avecIdentifiant = avecParametres
                    && operation.getParameters().stream().anyMatch(p -> "path".equals(p.getIn()));

            if (avecParametres || operation.getRequestBody() != null) {
                ajouter(operation, "400", "Requête invalide : champ, paramètre ou règle métier");
            }
            ajouter(operation, "401", "Jeton absent, expiré ou invalide");
            if (methode.hasMethodAnnotation(PreAuthorize.class)) {
                ajouter(operation, "403", "Rôle insuffisant ou ressource d'un autre médecin");
            }
            if (avecIdentifiant) {
                ajouter(operation, "404", "Ressource introuvable");
            }
            ajouter(operation, "429", "Trop de requêtes (limite de la Gateway)");
            ajouter(operation, "503", "Service indisponible (repli de la Gateway)");

            // Toutes les erreurs ont le même format : Problem Details (RFC 9457)
            operation.getResponses().forEach((code, reponse) -> {
                if (code.startsWith("4") || code.startsWith("5")) {
                    reponse.setContent(new Content().addMediaType(PROBLEM_JSON,
                            new MediaType().schema(new Schema<>().$ref("#/components/schemas/ProblemDetail"))));
                }
            });
            return operation;
        };
    }

    /** Déclare le schéma ProblemDetail utilisé par les réponses d'erreur. */
    @Bean
    OpenApiCustomizer schemaProblemDetail() {
        return openApi -> ModelConverters.getInstance(true).read(ProblemDetail.class)
                .forEach(openApi.getComponents()::addSchemas);
    }

    /** N'écrase pas une description plus précise déjà donnée par @ApiResponse. */
    private void ajouter(Operation operation, String code, String description) {
        if (!operation.getResponses().containsKey(code)) {
            operation.getResponses().addApiResponse(code, new ApiResponse().description(description));
        }
    }
}
