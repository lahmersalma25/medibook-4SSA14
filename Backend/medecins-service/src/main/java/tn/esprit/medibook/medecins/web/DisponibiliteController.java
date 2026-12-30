package tn.esprit.medibook.medecins.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tn.esprit.medibook.medecins.domain.StatutDisponibilite;
import tn.esprit.medibook.medecins.dto.*;
import tn.esprit.medibook.medecins.service.DisponibiliteService;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequiredArgsConstructor
@Tag(name = "Disponibilités", description = "Créneaux de consultation des médecins")
public class DisponibiliteController {

    private final DisponibiliteService disponibiliteService;

    @GetMapping("/api/medecins/{medecinId}/disponibilites")
    @Operation(summary = "Consulter les disponibilités d'un médecin",
            description = "Par défaut les 30 prochains jours. Filtres : date, ou du/au (92 jours max), statut.")
    @ApiResponse(responseCode = "200", description = "Liste des créneaux triés par date et heure")
    @ApiResponse(responseCode = "404", description = "Médecin introuvable")
    public List<DisponibiliteResponse> lister(
            @PathVariable Long medecinId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au,
            @RequestParam(required = false) StatutDisponibilite statut) {
        return disponibiliteService.lister(medecinId, date, du, au, statut);
    }

    @PostMapping("/api/medecins/{medecinId}/disponibilites")
    @PreAuthorize("hasAnyRole('MEDECIN','ADMIN')")
    @Operation(summary = "Ajouter un créneau (médecin propriétaire ou ADMIN)")
    @ApiResponse(responseCode = "201", description = "Créneau créé")
    @ApiResponse(responseCode = "409", description = "Chevauchement avec un créneau existant")
    public ResponseEntity<DisponibiliteResponse> creer(@PathVariable Long medecinId,
                                                       @Valid @RequestBody DisponibiliteRequest req) {
        DisponibiliteResponse cree = disponibiliteService.creer(medecinId, req);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/disponibilites/{id}").buildAndExpand(cree.id()).toUri()).body(cree);
    }

    @PostMapping("/api/medecins/{medecinId}/disponibilites/lot")
    @PreAuthorize("hasAnyRole('MEDECIN','ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Générer un planning de créneaux sur une période (médecin propriétaire ou ADMIN)",
            description = "Découpe une plage horaire quotidienne en créneaux ; les créneaux en chevauchement sont ignorés.")
    @ApiResponse(responseCode = "201", description = "Créneaux créés")
    @ApiResponse(responseCode = "409", description = "Aucun créneau n'a pu être créé")
    public List<DisponibiliteResponse> creerLot(@PathVariable Long medecinId, @Valid @RequestBody CreneauxLotRequest req) {
        return disponibiliteService.creerLot(medecinId, req);
    }

    @GetMapping("/api/disponibilites/{id}")
    @Operation(summary = "Consulter un créneau")
    public DisponibiliteResponse obtenir(@PathVariable Long id) {
        return disponibiliteService.obtenir(id);
    }

    @GetMapping("/api/disponibilites/{id}/verification")
    @Operation(summary = "Vérifier qu'un créneau est réservable (appel OpenFeign du service Rendez-vous)")
    public VerificationDisponibiliteResponse verifier(@PathVariable Long id) {
        return disponibiliteService.verifier(id);
    }

    @PutMapping("/api/disponibilites/{id}")
    @PreAuthorize("hasAnyRole('MEDECIN','ADMIN')")
    @Operation(summary = "Modifier les horaires d'un créneau non réservé")
    @ApiResponse(responseCode = "200", description = "Créneau modifié")
    @ApiResponse(responseCode = "409", description = "Créneau réservé ou chevauchement")
    public DisponibiliteResponse modifier(@PathVariable Long id, @Valid @RequestBody DisponibiliteRequest req) {
        return disponibiliteService.modifier(id, req);
    }

    @PatchMapping("/api/disponibilites/{id}/statut")
    @PreAuthorize("hasAnyRole('MEDECIN','ADMIN','SERVICE')")
    @Operation(summary = "Changer le statut d'un créneau",
            description = "RESERVEE/LIBRE (créneau réservé) : service Rendez-vous ou ADMIN. BLOQUEE/LIBRE (créneau bloqué) : médecin propriétaire ou ADMIN.")
    @ApiResponse(responseCode = "200", description = "Statut modifié")
    @ApiResponse(responseCode = "409", description = "Conflit de réservation (créneau déjà pris)")
    public DisponibiliteResponse changerStatut(@PathVariable Long id, @Valid @RequestBody ChangementStatutRequest req) {
        return disponibiliteService.changerStatut(id, req);
    }

    @DeleteMapping("/api/disponibilites/{id}")
    @PreAuthorize("hasAnyRole('MEDECIN','ADMIN')")
    @Operation(summary = "Supprimer un créneau non réservé")
    @ApiResponse(responseCode = "204", description = "Supprimé")
    @ApiResponse(responseCode = "409", description = "Créneau réservé")
    public ResponseEntity<Void> supprimer(@PathVariable Long id) {
        disponibiliteService.supprimer(id);
        return ResponseEntity.noContent().build();
    }
}
