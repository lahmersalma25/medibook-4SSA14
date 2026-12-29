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

    private Long id;
    private Long dossierPatientId;
    private Long medecinId;
    private Long rendezVousId;
    private LocalDateTime dateConsultation;
    private String motif;
    private String diagnostic;
    private String traitement;
    private String observations;
}
