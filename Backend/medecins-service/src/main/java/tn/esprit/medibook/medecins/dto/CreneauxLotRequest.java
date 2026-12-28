package tn.esprit.medibook.medecins.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Set;

/**
 * Génération d'un planning : découpe une plage horaire en créneaux consécutifs,
 * pour chaque jour de la période (filtré éventuellement par jours de la semaine).
 */
public record CreneauxLotRequest(
        @Schema(example = "2027-01-11") @NotNull @FutureOrPresent LocalDate du,
        @Schema(example = "2027-01-15") @NotNull LocalDate au,
        @Schema(type = "string", example = "09:00") @NotNull LocalTime heureDebut,
        @Schema(type = "string", example = "12:00") @NotNull LocalTime heureFin,
        @Schema(description = "Durée d'un créneau ; par défaut la durée de consultation du médecin", example = "30")
        @Min(5) @Max(240) Integer dureeMinutes,
        @Schema(description = "Jours concernés ; tous si vide", example = "[\"MONDAY\",\"WEDNESDAY\"]")
        Set<DayOfWeek> joursSemaine) {
}
