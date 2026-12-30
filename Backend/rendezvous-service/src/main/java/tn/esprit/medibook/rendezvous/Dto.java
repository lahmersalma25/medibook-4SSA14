package tn.esprit.medibook.rendezvous;

import jakarta.validation.constraints.*;
import java.time.*;

public class Dto {
    public record Demande(@Positive Long patientId, @Positive Long medecinId,
                          @NotNull @Positive Long disponibiliteId, LocalDate date,
                          LocalTime heureDebut, LocalTime heureFin,
                          @NotBlank @Size(max=500) String motif) {}
    public record Modification(@NotBlank @Size(max=500) String motif, @NotNull Long version) {}
    public record ChangementStatut(@NotNull Statut statut) {}
}
