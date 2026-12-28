package tn.esprit.medibook.medecins.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Événement reçu du microservice Rendez-vous (clés rendezvous.cree / rendezvous.annule).
 * Seuls les champs utiles sont lus ; les champs inconnus sont ignorés (tolérance aux évolutions du producer).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RendezVousEvenement(
        String type,
        Long rendezVousId,
        Long disponibiliteId,
        Long medecinId,
        String patientId) {
}
