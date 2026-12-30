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

    RendezVousController(RendezVousService service) { this.service = service; }

    @PostMapping
    @ResponseStatus(CREATED)
    RendezVous creer(@Valid @RequestBody Dto.Demande demande) { return service.creer(demande); }

    @GetMapping
    List<RendezVous> liste(@RequestParam(required=false) Long patientId,
                           @RequestParam(required=false) Long medecinId,
                           @RequestParam(required=false) Statut statut,
                           @RequestParam(required=false) LocalDate date,
                           @RequestParam(defaultValue="0") int page,
                           @RequestParam(defaultValue="20") int taille) {
        return service.liste(patientId, medecinId, statut, date, page, taille);
    }

    @GetMapping("/{id}")
    RendezVous lire(@PathVariable Long id) { return service.lire(id); }

    @PutMapping("/{id}")
    RendezVous modifier(@PathVariable Long id, @Valid @RequestBody Dto.Modification d) {
        return service.modifier(id, d);
    }

    @PatchMapping("/{id}/statut")
    RendezVous changer(@PathVariable Long id, @Valid @RequestBody Dto.ChangementStatut d) {
        return service.changer(id, d.statut());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(NO_CONTENT)
    void supprimer(@PathVariable Long id) { service.supprimer(id); }
}
