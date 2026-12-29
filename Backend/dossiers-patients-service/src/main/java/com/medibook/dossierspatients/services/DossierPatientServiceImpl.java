package com.medibook.dossierspatients.services;

import com.medibook.dossierspatients.dto.DossierPatientPatchDto;
import com.medibook.dossierspatients.dto.DossierPatientRequestDto;
import com.medibook.dossierspatients.dto.DossierPatientResponseDto;
import com.medibook.dossierspatients.entities.DossierPatient;
import com.medibook.dossierspatients.exceptions.DuplicateResourceException;
import com.medibook.dossierspatients.exceptions.ResourceNotFoundException;
import com.medibook.dossierspatients.repositories.DossierPatientRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class DossierPatientServiceImpl implements DossierPatientService {

    private final DossierPatientRepository dossierPatientRepository;
    private final VerificationDistanteService verificationDistante;
    private final SuiviRendezVousService suiviRendezVousService;

    @Override
    public DossierPatientResponseDto createDossier(DossierPatientRequestDto request) {
        // 1. Le patient doit exister dans utilisateurs-service (OpenFeign)
        verificationDistante.verifierPatient(request.getPatientId());
        // 2. Un seul dossier par patient
        ensurePatientIdAvailable(request.getPatientId());

        DossierPatient dossier = DossierPatient.builder()
                .patientId(request.getPatientId())
                .groupeSanguin(request.getGroupeSanguin())
                .allergies(request.getAllergies())
                .antecedentsMedicaux(request.getAntecedentsMedicaux())
                .build();

        DossierPatient saved = dossierPatientRepository.save(dossier);
        // Rendez-vous terminés reçus (RabbitMQ) avant la création du dossier
        suiviRendezVousService.rattacherSuivisEnAttente(saved);
        return DtoMapper.toDossierDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DossierPatientResponseDto> getAllDossiers() {
        return dossierPatientRepository.findAll().stream()
                .map(DtoMapper::toDossierDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public DossierPatientResponseDto getDossierById(Long id) {
        return DtoMapper.toDossierDto(findByIdOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public DossierPatientResponseDto getDossierByPatientId(Long patientId) {
        DossierPatient dossier = dossierPatientRepository.findByPatientId(patientId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Aucun dossier patient trouvé pour le patient d'identifiant : " + patientId
                ));
        return DtoMapper.toDossierDto(dossier);
    }

    @Override
    public DossierPatientResponseDto updateDossier(Long id, DossierPatientRequestDto request) {
        DossierPatient dossier = findByIdOrThrow(id);

        // Un dossier médical ne peut pas être réattribué à un autre patient.
        if (!dossier.getPatientId().equals(request.getPatientId())) {
            throw new DuplicateResourceException(
                    "Le patientId d'un dossier existant ne peut pas être modifié (dossier " + id + ")."
            );
        }
        dossier.setGroupeSanguin(request.getGroupeSanguin());
        dossier.setAllergies(request.getAllergies());
        dossier.setAntecedentsMedicaux(request.getAntecedentsMedicaux());

        return DtoMapper.toDossierDto(dossierPatientRepository.saveAndFlush(dossier));
    }

    @Override
    public DossierPatientResponseDto patchDossier(Long id, DossierPatientPatchDto request) {
        DossierPatient dossier = findByIdOrThrow(id);

        if (request.getGroupeSanguin() != null) {
            dossier.setGroupeSanguin(request.getGroupeSanguin());
        }
        if (request.getAllergies() != null) {
            dossier.setAllergies(request.getAllergies());
        }
        if (request.getAntecedentsMedicaux() != null) {
            dossier.setAntecedentsMedicaux(request.getAntecedentsMedicaux());
        }

        return DtoMapper.toDossierDto(dossierPatientRepository.saveAndFlush(dossier));
    }

    private DossierPatient findByIdOrThrow(Long id) {
        return dossierPatientRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Dossier patient introuvable avec l'identifiant : " + id
                ));
    }

    private void ensurePatientIdAvailable(Long patientId) {
        if (dossierPatientRepository.existsByPatientId(patientId)) {
            throw new DuplicateResourceException(
                    "Un dossier médical existe déjà pour le patient d'identifiant : " + patientId
            );
        }
    }
}
