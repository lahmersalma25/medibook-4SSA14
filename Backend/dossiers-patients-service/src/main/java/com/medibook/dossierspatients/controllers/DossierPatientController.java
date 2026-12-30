package com.medibook.dossierspatients.controllers;

import com.medibook.dossierspatients.dto.ConsultationRequestDto;
import com.medibook.dossierspatients.dto.ConsultationResponseDto;
import com.medibook.dossierspatients.dto.DossierPatientPatchDto;
import com.medibook.dossierspatients.dto.DossierPatientRequestDto;
import com.medibook.dossierspatients.dto.DossierPatientResponseDto;
import com.medibook.dossierspatients.services.ConsultationService;
import com.medibook.dossierspatients.services.DossierPatientService;
import com.medibook.dossierspatients.services.SuiviRendezVousService;
import com.medibook.dossierspatients.dto.SuiviRendezVousResponseDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/dossiers-patients")
@RequiredArgsConstructor
@Tag(name = "Dossiers patients", description = "Gestion des dossiers médicaux (pas de suppression définitive)")
public class DossierPatientController {

    private final DossierPatientService dossierPatientService;
    private final ConsultationService consultationService;
    private final SuiviRendezVousService suiviRendezVousService;

    @PostMapping
    @Operation(summary = "Créer un dossier médical pour un patient",
            description = "Rôle : MEDECIN.")
    @ApiResponse(responseCode = "201", description = "Dossier créé")
    @ApiResponse(responseCode = "400", description = "Données invalides, ou utilisateur sans le profil PATIENT")
    @ApiResponse(responseCode = "404", description = "Patient introuvable dans utilisateurs-service")
    @ApiResponse(responseCode = "409", description = "Un dossier existe déjà pour ce patient")
    @ApiResponse(responseCode = "503", description = "Un microservice nécessaire est indisponible")
    @ApiResponse(responseCode = "504", description = "Un microservice nécessaire répond trop lentement")
    @PreAuthorize("hasRole('MEDECIN')")
    public ResponseEntity<DossierPatientResponseDto> create(@Valid @RequestBody DossierPatientRequestDto request) {
        DossierPatientResponseDto created = dossierPatientService.createDossier(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.getId()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    @Operation(summary = "Lister les dossiers",
            description = "Rôle : MEDECIN.")
    @ApiResponse(responseCode = "200", description = "Liste des dossiers")
    @PreAuthorize("hasRole('MEDECIN')")
    public List<DossierPatientResponseDto> getAll() {
        return dossierPatientService.getAllDossiers();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter un dossier par son identifiant",
            description = "Rôles : MEDECIN, ou le PATIENT concerné.")
    @ApiResponse(responseCode = "200", description = "Dossier trouvé")
    @ApiResponse(responseCode = "404", description = "Dossier introuvable")
    @PreAuthorize("hasRole('MEDECIN') or @accesDossier.peutLireDossier(authentication, #id)")
    public DossierPatientResponseDto getById(@Parameter(description = "Identifiant du dossier", example = "1") @PathVariable Long id) {
        return dossierPatientService.getDossierById(id);
    }

    @GetMapping("/patient/{patientId}")
    @Operation(summary = "Rechercher le dossier d'un patient",
            description = "Rôles : MEDECIN, ou le PATIENT concerné.")
    @ApiResponse(responseCode = "200", description = "Dossier trouvé")
    @ApiResponse(responseCode = "404", description = "Aucun dossier pour ce patient")
    @PreAuthorize("hasRole('MEDECIN') or @accesDossier.estLePatient(authentication, #patientId)")
    public DossierPatientResponseDto getByPatientId(@Parameter(description = "Identifiant du patient (utilisateurs-service)", example = "501") @PathVariable Long patientId) {
        return dossierPatientService.getDossierByPatientId(patientId);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier un dossier (patientId non modifiable)",
            description = "Rôle : MEDECIN.")
    @ApiResponse(responseCode = "200", description = "Dossier modifié")
    @ApiResponse(responseCode = "404", description = "Dossier introuvable")
    @ApiResponse(responseCode = "409", description = "Le patient d'un dossier ne peut pas être changé")
    @PreAuthorize("hasRole('MEDECIN')")
    public DossierPatientResponseDto update(@Parameter(description = "Identifiant du dossier", example = "1") @PathVariable Long id,
                                            @Valid @RequestBody DossierPatientRequestDto request) {
        return dossierPatientService.updateDossier(id, request);
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Modifier partiellement un dossier (groupe sanguin, allergies, antécédents)",
            description = "Rôle : MEDECIN.")
    @ApiResponse(responseCode = "200", description = "Dossier modifié")
    @ApiResponse(responseCode = "404", description = "Dossier introuvable")
    @PreAuthorize("hasRole('MEDECIN')")
    public DossierPatientResponseDto patch(@Parameter(description = "Identifiant du dossier", example = "1") @PathVariable Long id,
                                           @Valid @RequestBody DossierPatientPatchDto request) {
        return dossierPatientService.patchDossier(id, request);
    }

    @PostMapping("/{id}/consultations")
    @Operation(summary = "Ajouter une consultation au dossier",
            description = "Rôle : MEDECIN.")
    @ApiResponse(responseCode = "201", description = "Consultation ajoutée")
    @ApiResponse(responseCode = "400", description = "Données invalides, ou rendez-vous d'un autre patient ou médecin")
    @ApiResponse(responseCode = "404", description = "Dossier, médecin ou rendez-vous introuvable")
    @ApiResponse(responseCode = "409", description = "Consultation déjà enregistrée pour ce rendez-vous, ou statut du rendez-vous non autorisé")
    @ApiResponse(responseCode = "503", description = "Un microservice nécessaire est indisponible")
    @ApiResponse(responseCode = "504", description = "Un microservice nécessaire répond trop lentement")
    @PreAuthorize("hasRole('MEDECIN')")
    public ResponseEntity<ConsultationResponseDto> addConsultation(@Parameter(description = "Identifiant du dossier", example = "1") @PathVariable Long id,
                                                                   @Valid @RequestBody ConsultationRequestDto request) {
        ConsultationResponseDto created = consultationService.addConsultation(id, request);
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/consultations/{id}").buildAndExpand(created.getId()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/{id}/consultations")
    @Operation(summary = "Historique des consultations du dossier (plus récente en premier)",
            description = "Rôles : MEDECIN, ou le PATIENT concerné.")
    @ApiResponse(responseCode = "200", description = "Historique du dossier")
    @ApiResponse(responseCode = "404", description = "Dossier introuvable")
    @PreAuthorize("hasRole('MEDECIN') or @accesDossier.peutLireDossier(authentication, #id)")
    public List<ConsultationResponseDto> getConsultations(@Parameter(description = "Identifiant du dossier", example = "1") @PathVariable Long id) {
        return consultationService.getConsultationsByDossierId(id);
    }

    @GetMapping("/{id}/suivis-rendez-vous")
    @Operation(summary = "Rendez-vous terminés reçus via RabbitMQ (A_DOCUMENTER / DOCUMENTE)",
            description = "Rôle : MEDECIN.")
    @ApiResponse(responseCode = "200", description = "Suivis du dossier")
    @ApiResponse(responseCode = "404", description = "Dossier introuvable")
    @PreAuthorize("hasRole('MEDECIN')")
    public List<SuiviRendezVousResponseDto> getSuivisRendezVous(@Parameter(description = "Identifiant du dossier", example = "1") @PathVariable Long id) {
        return suiviRendezVousService.getSuivisByDossier(id);
    }
}
