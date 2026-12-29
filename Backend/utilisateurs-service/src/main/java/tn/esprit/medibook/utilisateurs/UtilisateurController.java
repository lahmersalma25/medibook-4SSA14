package tn.esprit.medibook.utilisateurs;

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
public class UtilisateurController {

    private static final String ADMIN = "hasRole('ADMIN')";

    private final UtilisateurService service;

    public UtilisateurController(UtilisateurService service) {
        this.service = service;
    }

    @GetMapping("/moi")
    Dto.UtilisateurVue moi(@AuthenticationPrincipal Jwt jwt) {
        return Dto.UtilisateurVue.de(service.trouver(jwt.getSubject()));
    }

    @PutMapping("/moi")
    Dto.UtilisateurVue modifierMoi(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody Dto.Modification corps) {
        return Dto.UtilisateurVue.de(service.modifier(service.trouver(jwt.getSubject()), corps));
    }

    @GetMapping
    @PreAuthorize(ADMIN)
    PagedModel<Dto.UtilisateurVue> rechercher(@RequestParam(required = false) Role role,
                                              @RequestParam(required = false) Boolean actif,
                                              @RequestParam(defaultValue = "") String recherche,
                                              @ParameterObject @PageableDefault(size = 20, sort = "nom") Pageable page) {
        return new PagedModel<>(service.rechercher(role, actif, recherche, page).map(Dto.UtilisateurVue::de));
    }

    @PostMapping
    @PreAuthorize(ADMIN)
    @ResponseStatus(HttpStatus.CREATED)
    Dto.UtilisateurVue creer(@Valid @RequestBody Dto.Creation corps) {
        return Dto.UtilisateurVue.de(service.creer(corps));
    }

    /** MEDECIN et SERVICE : vérifications faites par les autres microservices avec le jeton relayé. */
    @GetMapping("/{id}")
    Dto.UtilisateurVue trouver(@PathVariable String id, Authentication auth) {
        return Dto.UtilisateurVue.de(soiMemeOuRole(id, auth, "ADMIN", "MEDECIN", "SERVICE"));
    }

    @PutMapping("/{id}")
    Dto.UtilisateurVue modifier(@PathVariable String id, @Valid @RequestBody Dto.Modification corps,
                                Authentication auth) {
        return Dto.UtilisateurVue.de(service.modifier(soiMemeOuRole(id, auth, "ADMIN"), corps));
    }

    @PatchMapping("/{id}/statut")
    @PreAuthorize(ADMIN)
    Dto.UtilisateurVue changerStatut(@PathVariable String id, @Valid @RequestBody Dto.ChangementStatut corps,
                                     @AuthenticationPrincipal Jwt jwt) {
        return Dto.UtilisateurVue.de(service.changerStatut(id, corps.actif(), idDe(jwt)));
    }

    @PatchMapping("/{id}/role")
    @PreAuthorize(ADMIN)
    Dto.UtilisateurVue changerRole(@PathVariable String id, @Valid @RequestBody Dto.ChangementRole corps,
                                   @AuthenticationPrincipal Jwt jwt) {
        return Dto.UtilisateurVue.de(service.changerRole(id, corps.role(), idDe(jwt)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize(ADMIN)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void supprimer(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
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
