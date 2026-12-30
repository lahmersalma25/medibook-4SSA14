package tn.esprit.medibook.rendezvous;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import java.time.*;

public class Dto {
    @Schema(example = "{\"disponibiliteId\": 10, \"motif\": \"Contrôle annuel\"}",
            description = "Seuls disponibiliteId et motif sont nécessaires : le médecin et l'horaire sont lus dans le créneau")
    public record Demande(@Positive Long patientId, @Positive Long medecinId,
                          @NotNull @Positive Long disponibiliteId, LocalDate date,
                          LocalTime heureDebut, LocalTime heureFin,
                          @NotBlank @Size(max=500) String motif) {}
    public record Modification(@Schema(example="Contrôle annuel") @NotBlank @Size(max=500) String motif,
                               @Schema(description="Version lue dans le rendez-vous", example="0") @NotNull Long version) {}
    public record ChangementStatut(@Schema(example="CONFIRME") @NotNull Statut statut) {}
}
