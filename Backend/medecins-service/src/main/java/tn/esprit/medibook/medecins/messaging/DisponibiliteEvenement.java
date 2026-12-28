package tn.esprit.medibook.medecins.messaging;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Événement publié sur medibook.medecins.exchange avec la clé disponibilite.{reservee|liberee|annulee|conflit}.
 * <p>
 * disponibilite.annulee : le médecin a bloqué un créneau déjà réservé -> Rendez-vous annule le RDV,
 * Notifications prévient le patient. disponibilite.conflit : un événement rendezvous.cree visait un créneau
 * déjà pris par un autre rendez-vous -> Rendez-vous doit compenser (saga).
 */
public record DisponibiliteEvenement(
        String type,
        Long disponibiliteId,
        Long medecinId,
        LocalDate date,
        LocalTime heureDebut,
        LocalTime heureFin,
        String statut,
        Long rendezVousId,
        String motif,
        Instant horodatage) {
}
