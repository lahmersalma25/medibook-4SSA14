package tn.esprit.medibook.medecins.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;

public record DisponibiliteRequest(
        @Schema(example = "2027-01-15") @NotNull @FutureOrPresent LocalDate date,
        @Schema(type = "string", example = "09:00") @NotNull LocalTime heureDebut,
        @Schema(type = "string", example = "09:30") @NotNull LocalTime heureFin,
        @Size(max = 255) String motif) {
}
