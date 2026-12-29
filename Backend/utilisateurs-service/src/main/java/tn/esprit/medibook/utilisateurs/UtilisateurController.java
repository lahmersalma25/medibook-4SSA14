package tn.esprit.medibook.utilisateurs;

import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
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

    private final UtilisateurService service;

    public UtilisateurController(UtilisateurService service) {
        this.service = service;
    }

    @GetMapping
    PagedModel<Dto.UtilisateurVue> rechercher(@RequestParam(required = false) Role role,
                                              @RequestParam(required = false) Boolean actif,
                                              @RequestParam(defaultValue = "") String recherche,
                                              @ParameterObject @PageableDefault(size = 20, sort = "nom") Pageable page) {
        return new PagedModel<>(service.rechercher(role, actif, recherche, page).map(Dto.UtilisateurVue::de));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Dto.UtilisateurVue creer(@Valid @RequestBody Dto.Creation corps) {
        return Dto.UtilisateurVue.de(service.creer(corps));
    }

    @GetMapping("/{id}")
    Dto.UtilisateurVue trouver(@PathVariable Long id) {
        return Dto.UtilisateurVue.de(service.trouver(id));
    }

    @PutMapping("/{id}")
    Dto.UtilisateurVue modifier(@PathVariable Long id, @Valid @RequestBody Dto.Modification corps) {
        return Dto.UtilisateurVue.de(service.modifier(id, corps));
    }

    @PatchMapping("/{id}/statut")
    Dto.UtilisateurVue changerStatut(@PathVariable Long id, @Valid @RequestBody Dto.ChangementStatut corps) {
        return Dto.UtilisateurVue.de(service.changerStatut(id, corps.actif()));
    }

    @PatchMapping("/{id}/role")
    Dto.UtilisateurVue changerRole(@PathVariable Long id, @Valid @RequestBody Dto.ChangementRole corps) {
        return Dto.UtilisateurVue.de(service.changerRole(id, corps.role()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void supprimer(@PathVariable Long id) {
        service.supprimer(id);
    }
}
