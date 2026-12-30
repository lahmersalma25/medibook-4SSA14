package com.medibook.dossierspatients.events;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDateTime;

/**
 * Événement CONSOMMÉ : publié par rendezvous-service (Fatma) quand un rendez-vous passe au statut TERMINE.
 * CONTRAT ATTENDU (à confirmer) : exchange "medibook.rendezvous.exchange", routing key "rendezvous.termine".
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RendezVousTermineEvent(
        String eventId,
        Long rendezVousId,
        Long patientId,
        Long medecinId,
        LocalDateTime dateRendezVous,
        String statut,
        LocalDateTime occurredAt
) {
}
