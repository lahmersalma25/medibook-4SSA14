package com.medibook.dossierspatients.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Requête de création ou de mise à jour d'une consultation médicale",
        // Exemple prérempli sans rendez-vous : il est facultatif
        example = """
                {
                  "medecinId": 1,
                  "dateConsultation": "2026-12-17T10:30:00",
                  "motif": "Contrôle annuel (fictif)",
                  "diagnostic": "Carence légère en fer",
                  "traitement": "Supplémentation en fer pendant 1 mois",
                  "observations": "Bilan sanguin de contrôle dans 4 semaines"
                }
                """)
public class ConsultationRequestDto {

    @NotNull(message = "L'identifiant du médecin est obligatoire")
    @Positive(message = "L'identifiant du médecin doit être strictement positif")
    @Schema(description = "Identifiant du médecin issu du microservice médecins", example = "1")
    private Long medecinId;

    @Positive(message = "L'identifiant du rendez-vous doit être strictement positif")
    @Schema(description = "Identifiant du rendez-vous issu du microservice rendez-vous (facultatif)", example = "5001")
    private Long rendezVousId;

    @NotNull(message = "La date de consultation est obligatoire")
    @Schema(description = "Date et heure de la consultation", example = "2026-12-17T10:30:00")
    private LocalDateTime dateConsultation;

    @NotBlank(message = "Le motif de consultation est obligatoire")
    @Size(max = 255, message = "Le motif ne doit pas dépasser 255 caractères")
    @Schema(description = "Motif de la consultation", example = "Contrôle annuel et fatigue persistante")
    private String motif;

    @Size(max = 4000, message = "Le diagnostic ne doit pas dépasser 4000 caractères")
    @Schema(description = "Diagnostic établi par le médecin", example = "Carence légère en fer")
    private String diagnostic;

    @Size(max = 4000, message = "Le traitement ne doit pas dépasser 4000 caractères")
    @Schema(description = "Traitement prescrit", example = "Supplémentation en fer pendant 1 mois")
    private String traitement;

    @Size(max = 4000, message = "Les observations ne doivent pas dépasser 4000 caractères")
    @Schema(description = "Observations complémentaires", example = "Bilan sanguin de contrôle prévu dans 4 semaines")
    private String observations;
}
