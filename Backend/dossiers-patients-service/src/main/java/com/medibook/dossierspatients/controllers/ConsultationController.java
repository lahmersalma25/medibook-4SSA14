package com.medibook.dossierspatients.controllers;

import com.medibook.dossierspatients.dto.ConsultationRequestDto;
import com.medibook.dossierspatients.dto.ConsultationResponseDto;
import com.medibook.dossierspatients.services.ConsultationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/consultations")
@RequiredArgsConstructor
@Tag(name = "Consultations", description = "Consultations rattachées à un dossier patient")
public class ConsultationController {

    private final ConsultationService consultationService;

    @GetMapping("/{id}")
    @Operation(summary = "Consulter une consultation",
            description = "Rôles : MEDECIN, ou le PATIENT concerné.")
    @ApiResponse(responseCode = "200", description = "Consultation trouvée")
    @ApiResponse(responseCode = "404", description = "Consultation introuvable")
    @PreAuthorize("hasRole('MEDECIN') or @accesDossier.peutLireConsultation(authentication, #id)")
    public ConsultationResponseDto getById(@Parameter(description = "Identifiant de la consultation", example = "1") @PathVariable Long id) {
        return consultationService.getConsultationById(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier une consultation (diagnostic, traitement, observations...)",
            description = "Rôle : MEDECIN.")
    @ApiResponse(responseCode = "200", description = "Consultation modifiée")
    @ApiResponse(responseCode = "404", description = "Consultation, médecin ou rendez-vous introuvable")
    @ApiResponse(responseCode = "409", description = "Une autre consultation existe déjà pour ce rendez-vous")
    @ApiResponse(responseCode = "503", description = "Un microservice nécessaire est indisponible")
    @ApiResponse(responseCode = "504", description = "Un microservice nécessaire répond trop lentement")
    @PreAuthorize("hasRole('MEDECIN')")
    public ConsultationResponseDto update(@Parameter(description = "Identifiant de la consultation", example = "1") @PathVariable Long id,
                                          @Valid @RequestBody ConsultationRequestDto request) {
        return consultationService.updateConsultation(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Supprimer une consultation fictive de test",
            description = "Rôle : MEDECIN.")
    @ApiResponse(responseCode = "204", description = "Consultation supprimée")
    @ApiResponse(responseCode = "404", description = "Consultation introuvable")
    @PreAuthorize("hasRole('MEDECIN')")
    public ResponseEntity<Void> delete(@Parameter(description = "Identifiant de la consultation", example = "1") @PathVariable Long id) {
        consultationService.deleteConsultation(id);
        return ResponseEntity.noContent().build();
    }
}
