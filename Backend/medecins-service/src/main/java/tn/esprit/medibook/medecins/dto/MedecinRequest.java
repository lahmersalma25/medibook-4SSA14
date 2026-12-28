package tn.esprit.medibook.medecins.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

/** Représentation complète d'un médecin pour POST et PUT (PUT remplace toute la ressource). */
public record MedecinRequest(
        @Schema(description = "Identifiant du compte dans le microservice Utilisateurs (subject Keycloak)",
                example = "8f1c2a8e-5b8d-4c1e-9d0a-1b2c3d4e5f60")
        @Size(max = 64) String utilisateurId,
        @Schema(example = "Ben Salah") @NotBlank @Size(max = 80) String nom,
        @Schema(example = "Amira") @NotBlank @Size(max = 80) String prenom,
        @Schema(example = "amira.bensalah@medibook.tn") @NotBlank @Email @Size(max = 150) String email,
        @Schema(example = "+216 71 000 000") @Pattern(regexp = "^[+0-9 ()-]{6,30}$", message = "format de téléphone invalide")
        String telephone,
        @Schema(example = "2") @NotNull Long specialiteId,
        @Schema(example = "12 rue de Marseille") @Size(max = 255) String adresseCabinet,
        @Schema(example = "Tunis") @NotBlank @Size(max = 80) String ville,
        @Schema(example = "60.00") @DecimalMin("0.0") @Digits(integer = 8, fraction = 2) BigDecimal tarifConsultation,
        @Schema(example = "30") @NotNull @Min(5) @Max(240) Integer dureeConsultationMinutes,
        @Size(max = 1000) String biographie) {
}
