package com.medibook.dossierspatients.services;

import com.medibook.dossierspatients.dto.ConsultationRequestDto;
import com.medibook.dossierspatients.dto.ConsultationResponseDto;
import com.medibook.dossierspatients.entities.Consultation;
import com.medibook.dossierspatients.entities.DossierPatient;
import com.medibook.dossierspatients.exceptions.DuplicateResourceException;
import com.medibook.dossierspatients.exceptions.ResourceNotFoundException;
import com.medibook.dossierspatients.repositories.ConsultationRepository;
import com.medibook.dossierspatients.repositories.DossierPatientRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class ConsultationServiceImpl implements ConsultationService {

    private final ConsultationRepository consultationRepository;
    private final DossierPatientRepository dossierPatientRepository;
    private final VerificationDistanteService verificationDistante;
    private final SuiviRendezVousService suiviRendezVousService;
    private final org.springframework.context.ApplicationEventPublisher eventPublisher;

    @Override
    public ConsultationResponseDto addConsultation(Long dossierId, ConsultationRequestDto request) {
        DossierPatient dossier = dossierPatientRepository.findById(dossierId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Impossible d'ajouter la consultation : dossier patient introuvable avec l'identifiant : " + dossierId
                ));

        // Vérifications synchrones (OpenFeign) : médecin puis rendez-vous
        verifierReferencesDistantes(dossier, request);

        if (request.getRendezVousId() != null
                && consultationRepository.existsByRendezVousId(request.getRendezVousId())) {
            throw new DuplicateResourceException(
                    "Une consultation existe déjà pour le rendez-vous d'identifiant : " + request.getRendezVousId()
            );
        }

        Consultation consultation = Consultation.builder()
                .medecinId(request.getMedecinId())
                .rendezVousId(request.getRendezVousId())
                .dateConsultation(request.getDateConsultation())
                .motif(request.getMotif())
                .diagnostic(request.getDiagnostic())
                .traitement(request.getTraitement())
                .observations(request.getObservations())
                .dossierPatient(dossier)
                .build();

        Consultation saved = consultationRepository.save(consultation);
        suiviRendezVousService.marquerDocumente(saved.getRendezVousId());
        // Publié dans RabbitMQ après le commit (voir ConsultationEventPublisher)
        eventPublisher.publishEvent(new com.medibook.dossierspatients.events.ConsultationAjouteeEvent(
                java.util.UUID.randomUUID().toString(),
                com.medibook.dossierspatients.events.ConsultationAjouteeEvent.TYPE,
                saved.getId(),
                saved.getMedecinId(),
                saved.getRendezVousId() != null,
                saved.getDateConsultation(),
                java.time.LocalDateTime.now()));
        return DtoMapper.toConsultationDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConsultationResponseDto> getConsultationsByDossierId(Long dossierId) {
        if (!dossierPatientRepository.existsById(dossierId)) {
            throw new ResourceNotFoundException(
                    "Dossier patient introuvable avec l'identifiant : " + dossierId
            );
        }

        return consultationRepository.findByDossierPatientIdOrderByDateConsultationDesc(dossierId)
                .stream()
                .map(DtoMapper::toConsultationDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ConsultationResponseDto getConsultationById(Long id) {
        return DtoMapper.toConsultationDto(findConsultationOrThrow(id));
    }

    @Override
    public ConsultationResponseDto updateConsultation(Long id, ConsultationRequestDto request) {
        Consultation consultation = findConsultationOrThrow(id);
        if (request.getRendezVousId() != null
                && consultationRepository.existsByRendezVousIdAndIdNot(request.getRendezVousId(), id)) {
            throw new DuplicateResourceException(
                    "Une autre consultation existe déjà pour le rendez-vous d'identifiant : " + request.getRendezVousId()
            );
        }
        // Revérification distante seulement si le médecin ou le rendez-vous change
        if (!java.util.Objects.equals(consultation.getMedecinId(), request.getMedecinId())
                || !java.util.Objects.equals(consultation.getRendezVousId(), request.getRendezVousId())) {
            verifierReferencesDistantes(consultation.getDossierPatient(), request);
        }
        consultation.setMedecinId(request.getMedecinId());
        consultation.setRendezVousId(request.getRendezVousId());
        consultation.setDateConsultation(request.getDateConsultation());
        consultation.setMotif(request.getMotif());
        consultation.setDiagnostic(request.getDiagnostic());
        consultation.setTraitement(request.getTraitement());
        consultation.setObservations(request.getObservations());
        suiviRendezVousService.marquerDocumente(request.getRendezVousId());

        return DtoMapper.toConsultationDto(consultationRepository.save(consultation));
    }

    @Override
    public void deleteConsultation(Long id) {
        Consultation consultation = findConsultationOrThrow(id);
        DossierPatient dossier = consultation.getDossierPatient();
        if (dossier != null) {
            dossier.removeConsultation(consultation);
        }
        consultationRepository.delete(consultation);
    }

    private void verifierReferencesDistantes(DossierPatient dossier, ConsultationRequestDto request) {
        verificationDistante.verifierMedecin(request.getMedecinId());
        if (request.getRendezVousId() != null) {
            verificationDistante.verifierRendezVous(
                    request.getRendezVousId(), dossier.getPatientId(), request.getMedecinId());
        }
    }

    private Consultation findConsultationOrThrow(Long id) {
        return consultationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Consultation introuvable avec l'identifiant : " + id
                ));
    }
}
