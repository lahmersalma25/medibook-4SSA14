package tn.esprit.medibook.medecins.messaging;

import java.time.Instant;

/** Événement publié sur medibook.medecins.exchange avec la clé medecin.{cree|modifie|active|desactive|supprime}. */
public record MedecinEvenement(
        String type,
        Long medecinId,
        String utilisateurId,
        String nom,
        String prenom,
        String email,
        String specialite,
        String ville,
        boolean actif,
        Instant horodatage) {
}
