package com.medibook.dossierspatients.services;

import com.medibook.dossierspatients.dto.SuiviRendezVousResponseDto;
import com.medibook.dossierspatients.entities.DossierPatient;
import com.medibook.dossierspatients.entities.StatutSuivi;
import com.medibook.dossierspatients.entities.SuiviRendezVous;
import com.medibook.dossierspatients.events.RendezVousTermineEvent;
import com.medibook.dossierspatients.exceptions.ResourceNotFoundException;
import com.medibook.dossierspatients.repositories.ConsultationRepository;
import com.medibook.dossierspatients.repositories.DossierPatientRepository;
import com.medibook.dossierspatients.repositories.SuiviRendezVousRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** Préparation du suivi médical à partir des événements "rendez-vous terminé". */
@Slf4j
@Service
@RequiredArgsConstructor
public class SuiviRendezVousService {

    private static final String STATUT_TERMINE = "TERMINE";

    private final SuiviRendezVousRepository suiviRepository;
    private final DossierPatientRepository dossierPatientRepository;
    private final ConsultationRepository consultationRepository;

    /**
     * Traite un événement reçu de RabbitMQ.
     * @return true si un suivi a été créé, false si l'événement a été ignoré (doublon ou statut non terminé).
     */
    public boolean traiterRendezVousTermine(RendezVousTermineEvent event) {
        if (event == null || event.rendezVousId() == null || event.patientId() == null) {
            // Message inexploitable : pas de nouvelle tentative, il part en DLQ
            throw new AmqpRejectAndDontRequeueException("Événement rendez-vous incomplet : " + event);
        }
        if (event.statut() != null && !STATUT_TERMINE.equalsIgnoreCase(event.statut())) {
            log.info("Événement ignoré : rendez-vous {} au statut {}", event.rendezVousId(), event.statut());
            return false;
        }
        // Idempotence : un rendez-vous n'est suivi qu'une seule fois
        if (suiviRepository.existsByRendezVousId(event.rendezVousId())) {
            log.info("Événement en double ignoré : rendez-vous {} déjà traité (eventId={})",
                    event.rendezVousId(), event.eventId());
            return false;
        }

        DossierPatient dossier = dossierPatientRepository.findByPatientId(event.patientId()).orElse(null);
        StatutSuivi statut;
        if (dossier == null) {
            statut = StatutSuivi.DOSSIER_ABSENT;
        } else if (consultationRepository.existsByRendezVousId(event.rendezVousId())) {
            statut = StatutSuivi.DOCUMENTE;
        } else {
            statut = StatutSuivi.A_DOCUMENTER;
        }

        SuiviRendezVous suivi = SuiviRendezVous.builder()
                .rendezVousId(event.rendezVousId())
                .eventId(event.eventId())
                .patientId(event.patientId())
                .medecinId(event.medecinId())
                .dossierPatientId(dossier != null ? dossier.getId() : null)
                .dateRendezVous(event.dateRendezVous())
                .statut(statut)
                .dateReception(LocalDateTime.now())
                .build();
        try {
            suiviRepository.saveAndFlush(suivi);
        } catch (DataIntegrityViolationException ex) {
            // Deux livraisons simultanées du même événement : la contrainte d'unicité tranche
            log.info("Événement en double ignoré (concurrence) : rendez-vous {}", event.rendezVousId());
            return false;
        }
        log.info("Suivi {} créé pour le rendez-vous {} (patient {})", statut, event.rendezVousId(), event.patientId());
        return true;
    }

    /** Appelé quand une consultation liée à un rendez-vous est enregistrée. */
    @Transactional
    public void marquerDocumente(Long rendezVousId) {
        if (rendezVousId == null) {
            return;
        }
        suiviRepository.findByRendezVousId(rendezVousId).ifPresent(s -> s.setStatut(StatutSuivi.DOCUMENTE));
    }

    /** Appelé à la création d'un dossier : rattache les rendez-vous terminés reçus avant le dossier. */
    @Transactional
    public void rattacherSuivisEnAttente(DossierPatient dossier) {
        suiviRepository.findByPatientIdAndDossierPatientIdIsNull(dossier.getPatientId()).forEach(s -> {
            s.setDossierPatientId(dossier.getId());
            s.setStatut(StatutSuivi.A_DOCUMENTER);
        });
    }

    @Transactional(readOnly = true)
    public List<SuiviRendezVousResponseDto> getSuivisByDossier(Long dossierId) {
        if (!dossierPatientRepository.existsById(dossierId)) {
            throw new ResourceNotFoundException("Dossier patient introuvable avec l'identifiant : " + dossierId);
        }
        return suiviRepository.findByDossierPatientIdOrderByDateRendezVousDesc(dossierId).stream()
                .map(s -> new SuiviRendezVousResponseDto(s.getId(), s.getRendezVousId(), s.getPatientId(),
                        s.getMedecinId(), s.getDossierPatientId(), s.getDateRendezVous(), s.getStatut(),
                        s.getDateReception()))
                .toList();
    }
}
