package tn.esprit.medibook.rendezvous;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;
import static org.springframework.http.HttpStatus.*;

@RestController
@RequestMapping("/api/rendezvous")
class RendezVousController {
    private final RendezVousService service;

    private final ServicesDistants distant;

    RendezVousController(RendezVousService service, ServicesDistants distant) {
        this.service = service;
        this.distant = distant;
    }

    private Demandeur acteur() {
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (!(auth instanceof org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken jwt))
            throw Demandeur.refuse();
        return Demandeur.identifier(jwt.getToken(), distant);
    }

    @PostMapping
    @ResponseStatus(CREATED)
    RendezVous creer(@Valid @RequestBody Dto.Demande demande) {
        var a = acteur();
        if (a.admin()) return service.creer(demande);
        if (a.patient() == null) throw Demandeur.refuse();
        return service.creer(new Dto.Demande(a.patient(), demande.medecinId(), demande.disponibiliteId(),
                demande.date(), demande.heureDebut(), demande.heureFin(), demande.motif()));
    }

    @GetMapping
    List<RendezVous> liste(@RequestParam(required=false) Long patientId,
                           @RequestParam(required=false) Long medecinId,
                           @RequestParam(required=false) Statut statut,
                           @RequestParam(required=false) LocalDate date,
                           @RequestParam(defaultValue="0") int page,
                           @RequestParam(defaultValue="20") int taille) {
        var a = acteur();
        if (a.patient() != null) patientId = a.patient();
        if (a.medecin() != null) medecinId = a.medecin();
        return service.liste(patientId, medecinId, statut, date, page, taille);
    }

    @GetMapping("/{id}")
    RendezVous lire(@PathVariable Long id) {
        var a = acteur();
        var r = service.lire(id);
        a.verifier(r);
        return r;
    }

    @PutMapping("/{id}")
    RendezVous modifier(@PathVariable Long id, @Valid @RequestBody Dto.Modification d) {
        if (!acteur().admin()) throw Demandeur.refuse();
        return service.modifier(id, d);
    }

    @PatchMapping("/{id}/statut")
    RendezVous changer(@PathVariable Long id, @Valid @RequestBody Dto.ChangementStatut d) {
        var a = acteur();
        a.verifier(service.lire(id));
        if (!a.admin() && (a.patient() != null) != (d.statut() == Statut.ANNULE)) throw Demandeur.refuse();
        return service.changer(id, d.statut());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(NO_CONTENT)
    void supprimer(@PathVariable Long id) {
        if (!acteur().admin()) throw Demandeur.refuse();
        service.supprimer(id);
    }
}
