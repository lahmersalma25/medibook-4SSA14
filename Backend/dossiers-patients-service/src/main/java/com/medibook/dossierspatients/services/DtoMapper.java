package com.medibook.dossierspatients.services;

import com.medibook.dossierspatients.dto.ConsultationResponseDto;
import com.medibook.dossierspatients.dto.DossierPatientResponseDto;
import com.medibook.dossierspatients.entities.Consultation;
import com.medibook.dossierspatients.entities.DossierPatient;

import java.util.List;

final class DtoMapper {

    private DtoMapper() {
    }

    static DossierPatientResponseDto toDossierDto(DossierPatient entity) {
        List<ConsultationResponseDto> consultations = entity.getConsultations() == null
                ? List.of()
                : entity.getConsultations().stream()
                        .map(DtoMapper::toConsultationDto)
                        .toList();

        return DossierPatientResponseDto.builder()
                .id(entity.getId())
                .patientId(entity.getPatientId())
                .groupeSanguin(entity.getGroupeSanguin())
                .allergies(entity.getAllergies())
                .antecedentsMedicaux(entity.getAntecedentsMedicaux())
                .dateCreation(entity.getDateCreation())
                .dateModification(entity.getDateModification())
                .consultations(consultations)
                .build();
    }

    static ConsultationResponseDto toConsultationDto(Consultation entity) {
        return ConsultationResponseDto.builder()
                .id(entity.getId())
                .dossierPatientId(entity.getDossierPatient() != null ? entity.getDossierPatient().getId() : null)
                .medecinId(entity.getMedecinId())
                .rendezVousId(entity.getRendezVousId())
                .dateConsultation(entity.getDateConsultation())
                .motif(entity.getMotif())
                .diagnostic(entity.getDiagnostic())
                .traitement(entity.getTraitement())
                .observations(entity.getObservations())
                .build();
    }
}
