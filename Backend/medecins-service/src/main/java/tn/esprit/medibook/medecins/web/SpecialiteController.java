package tn.esprit.medibook.medecins.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tn.esprit.medibook.medecins.dto.SpecialiteRequest;
import tn.esprit.medibook.medecins.dto.SpecialiteResponse;
import tn.esprit.medibook.medecins.service.SpecialiteService;

import java.util.List;

@RestController
@RequestMapping("/api/specialites")
@RequiredArgsConstructor
@Tag(name = "Spécialités", description = "Référentiel des spécialités médicales")
public class SpecialiteController {

    private final SpecialiteService specialiteService;

    @GetMapping
    @Operation(summary = "Lister les spécialités")
    public List<SpecialiteResponse> lister() {
        return specialiteService.lister();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter une spécialité")
    @ApiResponse(responseCode = "200", description = "Spécialité trouvée")
    @ApiResponse(responseCode = "404", description = "Spécialité introuvable")
    public SpecialiteResponse obtenir(@PathVariable Long id) {
        return specialiteService.obtenir(id);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Créer une spécialité (ADMIN)")
    @ApiResponse(responseCode = "201", description = "Spécialité créée")
    @ApiResponse(responseCode = "409", description = "Libellé déjà utilisé")
    public ResponseEntity<SpecialiteResponse> creer(@Valid @RequestBody SpecialiteRequest req) {
        SpecialiteResponse cree = specialiteService.creer(req);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(cree.id()).toUri()).body(cree);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Modifier une spécialité (ADMIN)")
    @ApiResponse(responseCode = "200", description = "Spécialité modifiée")
    @ApiResponse(responseCode = "409", description = "Libellé déjà utilisé")
    public SpecialiteResponse modifier(@PathVariable Long id, @Valid @RequestBody SpecialiteRequest req) {
        return specialiteService.modifier(id, req);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Supprimer une spécialité non utilisée (ADMIN)")
    @ApiResponse(responseCode = "204", description = "Supprimée")
    @ApiResponse(responseCode = "409", description = "Des médecins y sont rattachés")
    public ResponseEntity<Void> supprimer(@PathVariable Long id) {
        specialiteService.supprimer(id);
        return ResponseEntity.noContent().build();
    }
}
