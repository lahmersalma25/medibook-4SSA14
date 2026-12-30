package tn.esprit.medibook.rendezvous;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.springframework.http.HttpStatus.FORBIDDEN;

record Demandeur(Long patient, Long medecin, boolean admin) {
    static Demandeur identifier(Jwt jwt, ServicesDistants distant) {
        Map<String,Object> acces = jwt.getClaimAsMap("realm_access");
        if (acces == null || !(acces.get("roles") instanceof Collection<?> roles)) throw refuse();
        if (roles.contains("ADMIN")) return new Demandeur(null, null, true);
        if (roles.contains("MEDECIN")) return new Demandeur(null, distant.monProfil(), false);
        if (roles.contains("PATIENT")) {
            try {
                return new Demandeur(Long.valueOf(jwt.getClaimAsString("utilisateur_id")), null, false);
            } catch (NumberFormatException e) { throw refuse(); }
        }
        throw refuse();
    }

    void verifier(RendezVous r) {
        if (!admin && !r.patientId.equals(patient) && !r.medecinId.equals(medecin)) throw refuse();
    }

    static ResponseStatusException refuse() { return new ResponseStatusException(FORBIDDEN, "Action interdite pour ce compte"); }
}
