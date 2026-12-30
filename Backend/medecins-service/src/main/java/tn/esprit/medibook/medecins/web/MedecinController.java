package tn.esprit.medibook.medecins.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tn.esprit.medibook.medecins.dto.MedecinRequest;
import tn.esprit.medibook.medecins.dto.MedecinResponse;
import tn.esprit.medibook.medecins.dto.MedecinStatutRequest;
import tn.esprit.medibook.medecins.service.MedecinService;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/medecins")
@RequiredArgsConstructor
@Tag(name = "Médecins", description = "Profils des praticiens et recherche")
public class MedecinController {

    private final MedecinService medecinService;

    @GetMapping
    @Operation(summary = "Rechercher des praticiens",
            description = "Filtres combinables en query string, pagination et tri : ?specialiteId=2&ville=Tunis&disponibleLe=2027-01-15&page=0&size=20&sort=nom,asc")
    public PagedModel<MedecinResponse> rechercher(
            @Parameter(description = "Nom ou prénom (contient)") @RequestParam(required = false) String nom,
            @RequestParam(required = false) Long specialiteId,
            @RequestParam(required = false) String ville,
            @Parameter(description = "Ne garder que les médecins ayant un créneau LIBRE ce jour-là")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate disponibleLe,
            @Parameter(description = "ADMIN uniquement : inclure les médecins désactivés")
            @RequestParam(defaultValue = "false") boolean inclureInactifs,
            @ParameterObject @PageableDefault(size = 20, sort = {"nom", "prenom"}, direction = Sort.Direction.ASC) Pageable pageable) {
        return new PagedModel<>(medecinService.rechercher(nom, specialiteId, ville, disponibleLe, inclureInactifs, pageable));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter le profil d'un médecin")
    @ApiResponse(responseCode = "200", description = "Médecin trouvé")
    @ApiResponse(responseCode = "404", description = "Médecin introuvable")
    public MedecinResponse obtenir(@PathVariable Long id) {
        return medecinService.obtenir(id);
    }

    @GetMapping("/moi")
    @PreAuthorize("hasRole('MEDECIN')")
    @Operation(summary = "Profil du médecin connecté (MEDECIN)")
    @ApiResponse(responseCode = "200", description = "Profil trouvé")
    @ApiResponse(responseCode = "404", description = "Aucun profil lié à ce compte")
    public MedecinResponse profilConnecte() {
        return medecinService.profilConnecte();
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Créer un profil médecin (ADMIN)",
            description = "Si utilisateurId est fourni, le compte est vérifié auprès du microservice Utilisateurs (OpenFeign).")
    @ApiResponse(responseCode = "201", description = "Médecin créé (en-tête Location)")
    @ApiResponse(responseCode = "400", description = "Données invalides ou compte inexistant / sans rôle MEDECIN")
    @ApiResponse(responseCode = "404", description = "Spécialité introuvable")
    @ApiResponse(responseCode = "409", description = "Email ou compte déjà utilisé")
    @ApiResponse(responseCode = "503", description = "Service Utilisateurs indisponible")
    public ResponseEntity<MedecinResponse> creer(@Valid @RequestBody MedecinRequest req) {
        MedecinResponse cree = medecinService.creer(req);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(cree.id()).toUri()).body(cree);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','MEDECIN')")
    @Operation(summary = "Remplacer le profil (ADMIN ou médecin propriétaire)")
    @ApiResponse(responseCode = "200", description = "Profil modifié")
    @ApiResponse(responseCode = "403", description = "Pas propriétaire du profil")
    @ApiResponse(responseCode = "404", description = "Médecin ou spécialité introuvable")
    @ApiResponse(responseCode = "409", description = "Email ou compte déjà utilisé")
    public MedecinResponse modifier(@PathVariable Long id, @Valid @RequestBody MedecinRequest req) {
        return medecinService.modifier(id, req);
    }

    @PatchMapping("/{id}/statut")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Activer / désactiver un médecin (ADMIN)")
    public MedecinResponse changerStatut(@PathVariable Long id, @Valid @RequestBody MedecinStatutRequest req) {
        return medecinService.changerStatut(id, req.actif());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Supprimer un médecin (ADMIN)")
    @ApiResponse(responseCode = "204", description = "Supprimé")
    @ApiResponse(responseCode = "409", description = "Le médecin a des rendez-vous à venir")
    public ResponseEntity<Void> supprimer(@PathVariable Long id) {
        medecinService.supprimer(id);
        return ResponseEntity.noContent().build();
    }
}
