package tn.esprit.medibook.rendezvous;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;
import static org.springframework.http.HttpStatus.*;

@io.swagger.v3.oas.annotations.tags.Tag(name="Rendez-vous", description="Réserver, suivre et clore un rendez-vous")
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

    @Operation(summary="Réserver un rendez-vous", description="PATIENT : pour lui-même (patientId vient du jeton). ADMIN : pour un patient donné. Le créneau est vérifié puis réservé dans medecins-service.")
    @ApiResponse(responseCode="201", description="Rendez-vous créé, en attente de confirmation")
    @ApiResponse(responseCode="400", description="Motif ou créneau manquant, horaire passé")
    @ApiResponse(responseCode="404", description="Créneau ou patient introuvable")
    @ApiResponse(responseCode="409", description="Créneau déjà pris")
    @ApiResponse(responseCode="503", description="Service Médecins ou Utilisateurs indisponible")
    @PostMapping
    @ResponseStatus(CREATED)
    RendezVous creer(@Valid @RequestBody Dto.Demande demande) {
        var a = acteur();
        if (a.admin()) return service.creer(demande);
        if (a.patient() == null) throw Demandeur.refuse();
        return service.creer(new Dto.Demande(a.patient(), demande.medecinId(), demande.disponibiliteId(),
                demande.date(), demande.heureDebut(), demande.heureFin(), demande.motif()));
    }

    @Operation(summary="Lister les rendez-vous", description="PATIENT et MEDECIN : seulement les leurs, quels que soient les filtres. ADMIN : tous.")
    @ApiResponse(responseCode="200", description="Liste, triée par numéro")
    @ApiResponse(responseCode="400", description="Page négative ou taille hors de 1 à 100")
    @ApiResponse(responseCode="503", description="Service Médecins indisponible")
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

    @Operation(summary="Lire un rendez-vous", description="Patient ou médecin concerné, ou ADMIN.")
    @ApiResponse(responseCode="200", description="Rendez-vous trouvé")
    @ApiResponse(responseCode="404", description="Rendez-vous introuvable")
    @GetMapping("/{id}")
    RendezVous lire(@PathVariable Long id) {
        var a = acteur();
        var r = service.lire(id);
        a.verifier(r);
        return r;
    }

    @Operation(summary="Modifier le motif", description="ADMIN. La version lue évite d'écraser une modification plus récente.")
    @ApiResponse(responseCode="200", description="Motif modifié")
    @ApiResponse(responseCode="400", description="Données invalides")
    @ApiResponse(responseCode="404", description="Rendez-vous introuvable")
    @ApiResponse(responseCode="409", description="Rendez-vous déjà clos ou version dépassée")
    @PutMapping("/{id}")
    RendezVous modifier(@PathVariable Long id, @Valid @RequestBody Dto.Modification d) {
        if (!acteur().admin()) throw Demandeur.refuse();
        return service.modifier(id, d);
    }

    @Operation(summary="Changer le statut", description="MEDECIN : CONFIRME, REFUSE ou TERMINE. PATIENT : ANNULE. Un refus ou une annulation libère le créneau.")
    @ApiResponse(responseCode="200", description="Statut modifié")
    @ApiResponse(responseCode="400", description="Statut inconnu")
    @ApiResponse(responseCode="404", description="Rendez-vous introuvable")
    @ApiResponse(responseCode="409", description="Transition impossible, ou rendez-vous pas encore commencé")
    @ApiResponse(responseCode="503", description="Service Médecins indisponible")
    @PatchMapping("/{id}/statut")
    RendezVous changer(@PathVariable Long id, @Valid @RequestBody Dto.ChangementStatut d) {
        var a = acteur();
        a.verifier(service.lire(id));
        if (!a.admin() && (a.patient() != null) != (d.statut() == Statut.ANNULE)) throw Demandeur.refuse();
        return service.changer(id, d.statut());
    }

    @Operation(summary="Supprimer un rendez-vous clos", description="ADMIN. Un rendez-vous actif doit d'abord être annulé.")
    @ApiResponse(responseCode="204", description="Supprimé")
    @ApiResponse(responseCode="404", description="Rendez-vous introuvable")
    @ApiResponse(responseCode="409", description="Rendez-vous encore actif")
    @DeleteMapping("/{id}")
    @ResponseStatus(NO_CONTENT)
    void supprimer(@PathVariable Long id) {
        if (!acteur().admin()) throw Demandeur.refuse();
        service.supprimer(id);
    }
}
