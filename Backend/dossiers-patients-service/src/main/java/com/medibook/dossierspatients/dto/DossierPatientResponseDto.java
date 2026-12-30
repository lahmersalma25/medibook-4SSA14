package com.medibook.dossierspatients.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Représentation d'un dossier patient")
public class DossierPatientResponseDto {

    @Schema(description = "Identifiant du dossier patient", example = "1")
    private Long id;
    @Schema(description = "Identifiant du patient (utilisateurs-service)", example = "501")
    private Long patientId;
    @Schema(description = "Groupe sanguin du patient", example = "O+")
    private String groupeSanguin;
    @Schema(description = "Allergies connues", example = "Pénicilline, pollen")
    private String allergies;
    @Schema(description = "Antécédents médicaux du patient", example = "Asthme léger depuis l'enfance")
    private String antecedentsMedicaux;
    @Schema(description = "Date de création du dossier", example = "2026-12-01T09:00:00")
    private LocalDateTime dateCreation;
    @Schema(description = "Date de la dernière modification", example = "2026-12-17T10:30:00")
    private LocalDateTime dateModification;
    @Schema(description = "Consultations du dossier")
    private List<ConsultationResponseDto> consultations;
}
