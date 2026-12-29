package com.medibook.dossierspatients.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Requête de modification partielle d'un dossier patient")
public class DossierPatientPatchDto {

    @Pattern(
            regexp = "^(A|B|AB|O)[+-]$",
            message = "Le groupe sanguin doit être valide (ex: A+, A-, B+, B-, AB+, AB-, O+, O-)"
    )
    @Schema(description = "Groupe sanguin du patient", example = "A+")
    private String groupeSanguin;

    @Size(max = 2000, message = "Les allergies ne doivent pas dépasser 2000 caractères")
    @Schema(description = "Liste des allergies connues", example = "Arachides")
    private String allergies;

    @Size(max = 4000, message = "Les antécédents médicaux ne doivent pas dépasser 4000 caractères")
    @Schema(description = "Antécédents médicaux du patient", example = "Hypertension artérielle suivie")
    private String antecedentsMedicaux;
}
