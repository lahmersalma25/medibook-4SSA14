package tn.esprit.medibook.rendezvous;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import java.time.*;

/** Objets échangés par l'API REST. */
public class Dto {
    public record Demande(
            @Schema(description = "Obligatoire pour un ADMIN ; ignoré pour un patient, qui réserve toujours pour lui-même", example = "501")
            @Positive Long patientId,
            @Schema(description = "Créneau libre de medecins-service", example = "1") @NotNull @Positive Long disponibiliteId,
            @Schema(example = "Contrôle annuel") @NotBlank @Size(max=500) String motif) {}
    public record Modification(
            @Schema(example = "Contrôle et ordonnance") @NotBlank @Size(max=500) String motif,
            @Schema(description = "Version lue auparavant (verrou optimiste)", example = "0") @NotNull Long version) {}
    public record ChangementStatut(@Schema(example = "CONFIRME") @NotNull Statut statut) {}

    /** Réservation vérifiée auprès de Médecins et d'Utilisateurs : le client n'envoie ni l'horaire ni le médecin. */
    record Reservation(Long patientId, String patientNom, Long medecinId, Long disponibiliteId,
                       LocalDate date, LocalTime heureDebut, LocalTime heureFin) {}

    public record Vue(@Schema(example = "12") Long id, @Schema(example = "501") Long patientId,
                      @Schema(example = "Lina Mansour") String patientNom, @Schema(example = "1") Long medecinId,
                      @Schema(example = "4") Long disponibiliteId, LocalDate date,
                      @Schema(type = "string", example = "09:00:00") LocalTime heureDebut,
                      @Schema(type = "string", example = "09:30:00") LocalTime heureFin,
                      @Schema(example = "Contrôle annuel") String motif, Statut statut,
                      LocalDateTime dateCreation, @Schema(example = "0") Long version) {
        static Vue de(RendezVous r) {
            return new Vue(r.id, r.patientId, r.patientNom, r.medecinId, r.disponibiliteId, r.date,
                    r.heureDebut, r.heureFin, r.motif, r.statut, r.dateCreation, r.version);
        }
    }
}
