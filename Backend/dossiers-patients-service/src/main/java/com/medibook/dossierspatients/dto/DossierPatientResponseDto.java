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

    private Long id;
    private Long patientId;
    private String groupeSanguin;
    private String allergies;
    private String antecedentsMedicaux;
    private LocalDateTime dateCreation;
    private LocalDateTime dateModification;
    private List<ConsultationResponseDto> consultations;
}
