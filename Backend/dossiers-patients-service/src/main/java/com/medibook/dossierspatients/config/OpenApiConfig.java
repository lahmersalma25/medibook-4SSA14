package com.medibook.dossierspatients.config;

import com.medibook.dossierspatients.dto.ApiErrorResponse;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Codes de retour communs à toute l'API dans Swagger.
 * Les codes propres à une méthode (404, 409, 503...) restent écrits sur le contrôleur avec @ApiResponse.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    OpenApiCustomizer codesDeRetourCommuns() {
        return openApi -> {
            ModelConverters.getInstance().read(ApiErrorResponse.class).forEach(openApi.getComponents()::addSchemas);

            openApi.getPaths().values().forEach(chemin -> chemin.readOperations().forEach(operation -> {
                ApiResponses reponses = operation.getResponses();
                reponses.addApiResponse("401", new ApiResponse().description("Jeton absent, expiré ou invalide"));
                reponses.addApiResponse("403", new ApiResponse().description("Rôle insuffisant ou dossier d'un autre patient"));
                if (operation.getRequestBody() != null) {
                    reponses.putIfAbsent("400", new ApiResponse().description("Données invalides"));
                }
                // Les réponses sont toujours en JSON (Swagger affiche */* par défaut)
                reponses.values().stream().map(ApiResponse::getContent)
                        .filter(contenu -> contenu != null && contenu.containsKey("*/*"))
                        .forEach(contenu -> contenu.addMediaType("application/json", contenu.remove("*/*")));
                // Toutes les erreurs, sauf 401 (sans corps), ont le même format JSON
                reponses.forEach((code, reponse) -> {
                    if (!code.startsWith("2") && !code.equals("401")) {
                        reponse.setContent(new Content().addMediaType("application/json",
                                new MediaType().schema(new Schema<>().$ref("#/components/schemas/ApiErrorResponse"))));
                    }
                });
            }));
        };
    }
}
