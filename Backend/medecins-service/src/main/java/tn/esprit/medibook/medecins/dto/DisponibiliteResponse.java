package tn.esprit.medibook.medecins.dto;

import tn.esprit.medibook.medecins.domain.StatutDisponibilite;

import java.time.LocalDate;
import java.time.LocalTime;

public record DisponibiliteResponse(
        Long id,
        Long medecinId,
        LocalDate date,
        LocalTime heureDebut,
        LocalTime heureFin,
        StatutDisponibilite statut,
        Long rendezVousId,
        String motif) {
}
