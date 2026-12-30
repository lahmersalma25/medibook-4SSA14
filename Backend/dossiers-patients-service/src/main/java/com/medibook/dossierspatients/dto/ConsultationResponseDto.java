package com.medibook.dossierspatients.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Représentation d'une consultation médicale")
public class ConsultationResponseDto {

    @Schema(description = "Identifiant de la consultation", example = "1")
    private Long id;
    @Schema(description = "Identifiant du dossier patient", example = "1")
    private Long dossierPatientId;
    @Schema(description = "Identifiant du médecin (medecins-service)", example = "1")
    private Long medecinId;
    @Schema(description = "Identifiant du rendez-vous (rendezvous-service), vide si aucun", example = "5001")
    private Long rendezVousId;
    @Schema(description = "Date et heure de la consultation", example = "2026-12-17T10:30:00")
    private LocalDateTime dateConsultation;
    @Schema(description = "Motif de la consultation", example = "Contrôle annuel (fictif)")
    private String motif;
    @Schema(description = "Diagnostic établi par le médecin", example = "Carence légère en fer")
    private String diagnostic;
    @Schema(description = "Traitement prescrit", example = "Supplémentation en fer pendant 1 mois")
    private String traitement;
    @Schema(description = "Observations complémentaires", example = "Bilan sanguin de contrôle dans 4 semaines")
    private String observations;
}
