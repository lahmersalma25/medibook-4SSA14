package tn.esprit.medibook.medecins.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tn.esprit.medibook.medecins.domain.StatutDisponibilite;

/**
 * PATCH /api/disponibilites/{id}/statut.
 * <ul>
 *   <li>RESERVEE (+ rendezVousId) : appelé par le microservice Rendez-vous via OpenFeign ;</li>
 *   <li>LIBRE : libération (Rendez-vous) ou déblocage (médecin) ;</li>
 *   <li>BLOQUEE : le médecin se rend indisponible.</li>
 * </ul>
 */
public record ChangementStatutRequest(
        @NotNull StatutDisponibilite statut,
        @Schema(example = "42") Long rendezVousId,
        @Size(max = 255) String motif) {
}
