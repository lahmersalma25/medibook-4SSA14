package com.medibook.dossierspatients.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import com.medibook.dossierspatients.entities.StatutSuivi;

import java.time.LocalDateTime;

@Schema(description = "Rendez-vous terminé, reçu de rendezvous-service par RabbitMQ")
public record SuiviRendezVousResponseDto(
        @Schema(description = "Identifiant du suivi", example = "1")
        Long id,
        @Schema(description = "Identifiant du rendez-vous (rendezvous-service)", example = "5001")
        Long rendezVousId,
        @Schema(description = "Identifiant du patient (utilisateurs-service)", example = "501")
        Long patientId,
        @Schema(description = "Identifiant du médecin (medecins-service)", example = "1")
        Long medecinId,
        @Schema(description = "Identifiant du dossier, vide si le patient n'en a pas", example = "1")
        Long dossierPatientId,
        @Schema(description = "Date du rendez-vous terminé", example = "2026-12-17T10:00:00")
        LocalDateTime dateRendezVous,
        @Schema(description = "État du suivi", example = "A_DOCUMENTER")
        StatutSuivi statut,
        @Schema(description = "Date de réception du message RabbitMQ", example = "2026-12-17T10:31:00")
        LocalDateTime dateReception
) {
}
