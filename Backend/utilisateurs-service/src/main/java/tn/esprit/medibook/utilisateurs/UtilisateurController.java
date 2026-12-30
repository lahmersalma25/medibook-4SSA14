package tn.esprit.medibook.utilisateurs;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Arrays;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/utilisateurs")
@Tag(name = "Utilisateurs", description = "Comptes et profils des patients, des médecins et des administrateurs")
public class UtilisateurController {

    private static final String ADMIN = "hasRole('ADMIN')";
    private static final String ID = "Numéro MediBook (501) ou identifiant Keycloak (UUID)";

    private final UtilisateurService service;

    public UtilisateurController(UtilisateurService service) {
        this.service = service;
    }

    @GetMapping("/moi")
    @Operation(summary = "Consulter mon compte", description = "Rôles : tout utilisateur connecté.")
    @ApiResponse(responseCode = "200", description = "Compte du porteur du jeton")
    @ApiResponse(responseCode = "404", description = "Utilisateur introuvable")
    Dto.UtilisateurVue moi(@AuthenticationPrincipal Jwt jwt) {
        return Dto.UtilisateurVue.de(service.trouver(jwt.getSubject()));
    }

    @PutMapping("/moi")
    @Operation(summary = "Modifier mon profil", description = "Rôles : tout utilisateur connecté. L'email et le rôle ne sont pas modifiables ici.")
    @ApiResponse(responseCode = "200", description = "Profil modifié")
    @ApiResponse(responseCode = "404", description = "Utilisateur introuvable")
    @ApiResponse(responseCode = "409", description = "Compte modifié entre-temps")
    @ApiResponse(responseCode = "503", description = "Keycloak indisponible, rien n'a été modifié")
    Dto.UtilisateurVue modifierMoi(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody Dto.Modification corps) {
        return Dto.UtilisateurVue.de(service.modifier(service.trouver(jwt.getSubject()), corps));
    }

    @GetMapping
    @Operation(summary = "Rechercher des comptes", description = "Rôle : ADMIN. Résultat paginé ; les filtres se combinent.")
    @ApiResponse(responseCode = "200", description = "Page de comptes")
    @PreAuthorize(ADMIN)
    PagedModel<Dto.UtilisateurVue> rechercher(@Parameter(description = "Filtrer par rôle")
                                              @RequestParam(required = false) Role role,
                                              @Parameter(description = "true : comptes actifs, false : comptes désactivés")
                                              @RequestParam(required = false) Boolean actif,
                                              @Parameter(description = "Partie du nom, du prénom ou de l'email")
                                              @RequestParam(defaultValue = "") String recherche,
                                              @ParameterObject @PageableDefault(size = 20, sort = "nom") Pageable page) {
        return new PagedModel<>(service.rechercher(role, actif, recherche, page).map(Dto.UtilisateurVue::de));
    }

    @PostMapping
    @Operation(summary = "Créer un compte avec le rôle choisi", description = "Rôle : ADMIN. Le compte est créé dans Keycloak et dans la base.")
    @ApiResponse(responseCode = "201", description = "Compte créé")
    @ApiResponse(responseCode = "409", description = "Email déjà utilisé")
    @ApiResponse(responseCode = "503", description = "Keycloak indisponible, rien n'a été modifié")
    @PreAuthorize(ADMIN)
    @ResponseStatus(HttpStatus.CREATED)
    Dto.UtilisateurVue creer(@Valid @RequestBody Dto.Creation corps) {
        return Dto.UtilisateurVue.de(service.creer(corps));
    }

    /** MEDECIN et SERVICE : vérifications faites par les autres microservices avec le jeton relayé. */
    @GetMapping("/{id}")
    @Operation(summary = "Consulter un compte", description = "Rôles : ADMIN, MEDECIN, SERVICE, ou le titulaire du compte. Appelé en OpenFeign par les autres microservices.")
    @ApiResponse(responseCode = "200", description = "Compte trouvé")
    @ApiResponse(responseCode = "400", description = "Identifiant invalide")
    @ApiResponse(responseCode = "404", description = "Utilisateur introuvable")
    Dto.UtilisateurVue trouver(@Parameter(description = ID, example = "501") @PathVariable String id, Authentication auth) {
        return Dto.UtilisateurVue.de(soiMemeOuRole(id, auth, "ADMIN", "MEDECIN", "SERVICE"));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier le profil d'un compte", description = "Rôles : ADMIN, ou le titulaire du compte.")
    @ApiResponse(responseCode = "200", description = "Profil modifié")
    @ApiResponse(responseCode = "404", description = "Utilisateur introuvable")
    @ApiResponse(responseCode = "409", description = "Compte modifié entre-temps")
    @ApiResponse(responseCode = "503", description = "Keycloak indisponible, rien n'a été modifié")
    Dto.UtilisateurVue modifier(@Parameter(description = ID, example = "501") @PathVariable String id, @Valid @RequestBody Dto.Modification corps,
                                Authentication auth) {
        return Dto.UtilisateurVue.de(service.modifier(soiMemeOuRole(id, auth, "ADMIN"), corps));
    }

    @PatchMapping("/{id}/statut")
    @Operation(summary = "Activer ou désactiver un compte", description = "Rôle : ADMIN. La désactivation ferme les sessions et publie l'événement utilisateur.ferme.")
    @ApiResponse(responseCode = "200", description = "Statut modifié")
    @ApiResponse(responseCode = "404", description = "Utilisateur introuvable")
    @ApiResponse(responseCode = "409", description = "Action impossible sur son propre compte")
    @ApiResponse(responseCode = "503", description = "Keycloak indisponible, rien n'a été modifié")
    @PreAuthorize(ADMIN)
    Dto.UtilisateurVue changerStatut(@Parameter(description = ID, example = "501") @PathVariable String id, @Valid @RequestBody Dto.ChangementStatut corps,
                                     @AuthenticationPrincipal Jwt jwt) {
        return Dto.UtilisateurVue.de(service.changerStatut(id, corps.actif(), idDe(jwt)));
    }

    @PatchMapping("/{id}/role")
    @Operation(summary = "Changer le rôle d'un compte", description = "Rôle : ADMIN. L'utilisateur doit se reconnecter pour obtenir son nouveau rôle.")
    @ApiResponse(responseCode = "200", description = "Rôle modifié")
    @ApiResponse(responseCode = "404", description = "Utilisateur introuvable")
    @ApiResponse(responseCode = "409", description = "Action impossible sur son propre compte")
    @ApiResponse(responseCode = "503", description = "Keycloak indisponible, rien n'a été modifié")
    @PreAuthorize(ADMIN)
    Dto.UtilisateurVue changerRole(@Parameter(description = ID, example = "501") @PathVariable String id, @Valid @RequestBody Dto.ChangementRole corps,
                                   @AuthenticationPrincipal Jwt jwt) {
        return Dto.UtilisateurVue.de(service.changerRole(id, corps.role(), idDe(jwt)));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Supprimer un compte", description = "Rôle : ADMIN. Supprime aussi le compte Keycloak et publie l'événement utilisateur.ferme.")
    @ApiResponse(responseCode = "204", description = "Compte supprimé")
    @ApiResponse(responseCode = "404", description = "Utilisateur introuvable")
    @ApiResponse(responseCode = "409", description = "Action impossible sur son propre compte")
    @ApiResponse(responseCode = "503", description = "Keycloak indisponible, rien n'a été modifié")
    @PreAuthorize(ADMIN)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void supprimer(@Parameter(description = ID, example = "501") @PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
        service.supprimer(id, idDe(jwt));
    }

    /** Sans l'un des rôles, seul son propre compte est accessible ; un autre compte donne 403, qu'il existe ou non. */
    private Utilisateur soiMemeOuRole(String id, Authentication auth, String... roles) {
        if (auth.getAuthorities().stream().anyMatch(a -> Arrays.asList(roles).contains(a.getAuthority().substring(5)))) {
            return service.trouver(id);
        }
        Utilisateur moi = service.trouver(auth.getName());
        if (!id.equals(moi.getId().toString()) && !id.equalsIgnoreCase(auth.getName())) {
            throw new AccessDeniedException("Compte d'un autre utilisateur");
        }
        return moi;
    }

    private static UUID idDe(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
