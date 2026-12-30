package tn.esprit.medibook.analytique;

import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.*;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Analytique", description = "Chiffres agrégés et conseils, sans aucune donnée de patient. Rôle ADMIN.")
@RestController
@RequestMapping(value = "/api/analytique", produces = MediaType.APPLICATION_JSON_VALUE)
class AnalytiqueController {

    private final AnalytiqueService service;

    AnalytiqueController(AnalytiqueService service) {
        this.service = service;
    }

    @Operation(summary = "Indicateurs de la période", description = "Calculés à partir des événements RabbitMQ reçus.")
    @ApiResponse(responseCode = "200", description = "Indicateurs calculés")
    @GetMapping("/indicateurs")
    Dto.Indicateurs indicateurs(@Parameter(description = "Nombre de jours étudiés, de 1 à 365")
                                @RequestParam(defaultValue = "30") @Min(1) @Max(365) int jours) {
        return service.indicateurs(jours);
    }

    @Operation(summary = "Aide à la décision", description = "Conseils déduits des indicateurs par des règles à seuils.")
    @ApiResponse(responseCode = "200", description = "Conseils, du plus urgent au moins urgent")
    @GetMapping("/recommandations")
    List<Dto.Recommandation> recommandations(@Parameter(description = "Nombre de jours étudiés, de 1 à 365")
                                             @RequestParam(defaultValue = "30") @Min(1) @Max(365) int jours) {
        return service.recommandations(jours);
    }
}
