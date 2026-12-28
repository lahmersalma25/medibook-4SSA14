package tn.esprit.medibook.medecins.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SpecialiteRequest(
        @Schema(example = "Neurologie") @NotBlank @Size(max = 100) String libelle,
        @Schema(example = "Maladies du système nerveux") @Size(max = 500) String description) {
}
