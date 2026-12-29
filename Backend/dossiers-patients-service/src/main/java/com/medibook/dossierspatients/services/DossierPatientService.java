package com.medibook.dossierspatients.services;

import com.medibook.dossierspatients.dto.DossierPatientPatchDto;
import com.medibook.dossierspatients.dto.DossierPatientRequestDto;
import com.medibook.dossierspatients.dto.DossierPatientResponseDto;

import java.util.List;

public interface DossierPatientService {

    DossierPatientResponseDto createDossier(DossierPatientRequestDto request);

    List<DossierPatientResponseDto> getAllDossiers();

    DossierPatientResponseDto getDossierById(Long id);

    DossierPatientResponseDto getDossierByPatientId(Long patientId);

    DossierPatientResponseDto updateDossier(Long id, DossierPatientRequestDto request);

    DossierPatientResponseDto patchDossier(Long id, DossierPatientPatchDto request);
}
