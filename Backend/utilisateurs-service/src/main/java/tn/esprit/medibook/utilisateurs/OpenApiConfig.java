package tn.esprit.medibook.utilisateurs;

import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import java.util.Map;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.ProblemDetail;

/**
 * Codes de retour communs à toute l'API dans Swagger.
 * Les codes propres à une méthode (404, 409, 503...) sont écrits sur le contrôleur avec @ApiResponse.
 */
@Configuration
public class OpenApiConfig {

    private static final String ERREUR = "application/problem+json";

    @Bean
    OpenApiCustomizer codesDeRetourCommuns() {
        return openApi -> {
            ModelConverters.getInstance().read(ProblemDetail.class).forEach(openApi.getComponents()::addSchemas);
            openApi.getPaths().values().forEach(chemin -> chemin.readOperations().forEach(OpenApiConfig::completer));
        };
    }

    private static void completer(Operation operation) {
        ApiResponses reponses = operation.getResponses();
        // Liste vide = @SecurityRequirements : l'inscription et la connexion sont publiques.
        boolean publique = operation.getSecurity() != null && operation.getSecurity().isEmpty();
        if (!publique) {
            reponses.putIfAbsent("401", new ApiResponse().description("Jeton absent, expiré ou invalide (réponse sans corps)"));
            reponses.putIfAbsent("403", new ApiResponse().description("Rôle insuffisant ou compte d'un autre utilisateur"));
        }
        if (operation.getRequestBody() != null) {
            reponses.putIfAbsent("400", new ApiResponse().description("Données invalides, détaillées champ par champ dans « erreurs »"));
        }
        reponses.forEach((code, reponse) -> {
            if (code.startsWith("2")) {
                Content contenu = reponse.getContent();
                if (contenu != null && contenu.containsKey("*/*")) { // Swagger affiche */* par défaut
                    contenu.addMediaType("application/json", contenu.remove("*/*"));
                }
            } else if (publique || !code.equals("401")) {
                reponse.setContent(new Content().addMediaType(ERREUR, new MediaType()
                        .schema(new Schema<>().$ref("#/components/schemas/ProblemDetail"))
                        .example(Map.of("type", "about:blank", "status", Integer.valueOf(code),
                                "detail", reponse.getDescription()))));
            }
        });
    }
}
