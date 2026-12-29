package com.medibook.dossierspatients.dto;

import com.medibook.dossierspatients.entities.StatutSuivi;

import java.time.LocalDateTime;

public record SuiviRendezVousResponseDto(
        Long id,
        Long rendezVousId,
        Long patientId,
        Long medecinId,
        Long dossierPatientId,
        LocalDateTime dateRendezVous,
        StatutSuivi statut,
        LocalDateTime dateReception
) {
}
