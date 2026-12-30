package tn.esprit.medibook.rendezvous;

import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import org.springframework.data.web.PagedModel;
import org.springframework.web.bind.annotation.*;
import static org.springframework.http.HttpStatus.*;

@RestController
@RequestMapping("/api/rendezvous")
@Tag(name = "Rendez-vous", description = "Réservation d'un créneau et suivi du rendez-vous jusqu'à la consultation")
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
    @Operation(summary = "Réserver un créneau", description = "Rôles : PATIENT (pour lui-même) ou ADMIN. Le compte est vérifié "
            + "auprès de utilisateurs-service et le créneau auprès de medecins-service (OpenFeign).")
    @ApiResponse(responseCode = "201", description = "Rendez-vous créé, en attente de confirmation du médecin")
    @ApiResponse(responseCode = "404", description = "Créneau ou patient introuvable")
    @ApiResponse(responseCode = "409", description = "Créneau déjà pris")
    @ApiResponse(responseCode = "503", description = "Médecins, Utilisateurs ou Keycloak indisponible : rien n'est réservé")
    Dto.Vue creer(@Valid @RequestBody Dto.Demande demande) {
        var a = acteur();
        if (a.medecin() != null) throw Demandeur.refuse();
        return Dto.Vue.de(service.creer(a.admin() ? demande
                : new Dto.Demande(a.patient(), demande.disponibiliteId(), demande.motif())));
    }

    @GetMapping
    @Operation(summary = "Rechercher des rendez-vous", description = "Un patient ne voit que les siens, un médecin que son agenda, "
            + "un ADMIN les voit tous. Résultat paginé et trié par date ; les filtres se combinent.")
    @ApiResponse(responseCode = "200", description = "Page de rendez-vous")
    @ApiResponse(responseCode = "400", description = "Paramètre invalide")
    PagedModel<Dto.Vue> liste(@Parameter(description = "Pris en compte pour un MEDECIN ou un ADMIN") @RequestParam(required=false) Long patientId,
                              @Parameter(description = "Pris en compte pour un PATIENT ou un ADMIN") @RequestParam(required=false) Long medecinId,
                              @RequestParam(required=false) Statut statut,
                              @Parameter(description = "Un jour précis") @RequestParam(required=false) LocalDate date,
                              @Parameter(description = "À partir de ce jour") @RequestParam(required=false) LocalDate du,
                              @Parameter(description = "Jusqu'à ce jour inclus") @RequestParam(required=false) LocalDate au,
                              @RequestParam(defaultValue="0") @Min(0) int page,
                              @RequestParam(defaultValue="20") @Min(1) @Max(100) int taille) {
        var a = acteur();
        var filtre = new RendezVousService.Filtre(a.patient() != null ? a.patient() : patientId,
                a.medecin() != null ? a.medecin() : medecinId, statut, date, du, au);
        return new PagedModel<>(service.liste(filtre, page, taille).map(Dto.Vue::de));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter un rendez-vous", description = "Rôles : le patient ou le médecin concerné, ou ADMIN.")
    @ApiResponse(responseCode = "200", description = "Rendez-vous trouvé")
    @ApiResponse(responseCode = "404", description = "Rendez-vous introuvable")
    Dto.Vue lire(@Parameter(example = "12") @PathVariable Long id) {
        var a = acteur();
        var r = service.lire(id);
        a.verifier(r);
        return Dto.Vue.de(r);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Corriger le motif", description = "Rôle : ADMIN. Seul un rendez-vous en attente ou confirmé est modifiable.")
    @ApiResponse(responseCode = "200", description = "Motif modifié")
    @ApiResponse(responseCode = "404", description = "Rendez-vous introuvable")
    @ApiResponse(responseCode = "409", description = "Rendez-vous clos ou modifié entre-temps")
    Dto.Vue modifier(@Parameter(example = "12") @PathVariable Long id, @Valid @RequestBody Dto.Modification d) {
        if (!acteur().admin()) throw Demandeur.refuse();
        return Dto.Vue.de(service.modifier(id, d));
    }

    @PatchMapping("/{id}/statut")
    @Operation(summary = "Confirmer, refuser, annuler ou terminer", description = "PATIENT : ANNULE uniquement. MEDECIN concerné et ADMIN : "
            + "CONFIRME, REFUSE, ANNULE ou TERMINE. Un refus ou une annulation libère le créneau ; chaque changement est publié sur RabbitMQ.")
    @ApiResponse(responseCode = "200", description = "Statut modifié")
    @ApiResponse(responseCode = "404", description = "Rendez-vous introuvable")
    @ApiResponse(responseCode = "409", description = "Transition impossible, ou rendez-vous pas encore commencé")
    @ApiResponse(responseCode = "503", description = "medecins-service indisponible : le statut n'a pas changé")
    Dto.Vue changer(@Parameter(example = "12") @PathVariable Long id, @Valid @RequestBody Dto.ChangementStatut d) {
        var a = acteur();
        a.verifier(service.lire(id));
        if (a.patient() != null && d.statut() != Statut.ANNULE) throw Demandeur.refuse();
        return Dto.Vue.de(service.changer(id, d.statut()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(NO_CONTENT)
    @Operation(summary = "Supprimer un rendez-vous clos", description = "Rôle : ADMIN. Un rendez-vous actif doit d'abord être annulé.")
    @ApiResponse(responseCode = "204", description = "Rendez-vous supprimé")
    @ApiResponse(responseCode = "404", description = "Rendez-vous introuvable")
    @ApiResponse(responseCode = "409", description = "Rendez-vous encore actif")
    void supprimer(@Parameter(example = "12") @PathVariable Long id) {
        if (!acteur().admin()) throw Demandeur.refuse();
        service.supprimer(id);
    }
}
