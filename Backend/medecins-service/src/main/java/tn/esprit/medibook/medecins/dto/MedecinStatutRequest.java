package tn.esprit.medibook.medecins.dto;

import jakarta.validation.constraints.NotNull;

/** PATCH /api/medecins/{id}/statut : activer ou désactiver un praticien. */
public record MedecinStatutRequest(@NotNull Boolean actif) {
}
