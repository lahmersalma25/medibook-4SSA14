package tn.esprit.medibook.medecins.dto;

import tn.esprit.medibook.medecins.domain.StatutDisponibilite;

import java.time.LocalDate;
import java.time.LocalTime;

/** Réponse légère destinée au microservice Rendez-vous (vérification avant réservation). */
public record VerificationDisponibiliteResponse(
        Long disponibiliteId,
        Long medecinId,
        boolean medecinActif,
        LocalDate date,
        LocalTime heureDebut,
        LocalTime heureFin,
        StatutDisponibilite statut,
        boolean reservable) {
}
