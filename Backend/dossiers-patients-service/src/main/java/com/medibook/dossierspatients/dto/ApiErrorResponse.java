package com.medibook.dossierspatients.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Format commun des erreurs")
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public class ApiErrorResponse {

    @Schema(description = "Date de l'erreur", example = "2026-12-17T10:30:00")
    private LocalDateTime timestamp;
    @Schema(description = "Code HTTP", example = "404")
    private int status;
    @Schema(description = "Nom de l'erreur HTTP", example = "Not Found")
    private String error;
    @Schema(description = "Explication en français", example = "Dossier patient introuvable")
    private String message;
    @Schema(description = "Adresse appelée", example = "/api/dossiers-patients/99")
    private String path;
    @Schema(description = "Champs invalides, seulement pour une erreur de validation (400)")
    private Map<String, String> validationErrors;
}
