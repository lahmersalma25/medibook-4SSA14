package com.medibook.dossierspatients.events;

import java.time.LocalDateTime;

/**
 * Événement PUBLIÉ vers analytique-service (indicateurs agrégés).
 * Volontairement SANS donnée médicale sensible ni identifiant patient :
 * pas de diagnostic, traitement, observations, motif ni patientId.
 */
public record ConsultationAjouteeEvent(
        String eventId,
        String type,
        Long consultationId,
        Long medecinId,
        boolean avecRendezVous,
        LocalDateTime dateConsultation,
        LocalDateTime occurredAt
) {
    public static final String TYPE = "CONSULTATION_AJOUTEE";
}
