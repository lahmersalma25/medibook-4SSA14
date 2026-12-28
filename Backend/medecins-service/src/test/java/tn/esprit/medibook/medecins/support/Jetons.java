package tn.esprit.medibook.medecins.support;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.Arrays;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

/** JWT de test équivalents à ceux émis par Keycloak (sub + rôles). */
public final class Jetons {

    public static final String SUB_ADMIN = "admin-0001";
    public static final String SUB_MEDECIN = "medecin-0001";
    public static final String SUB_AUTRE_MEDECIN = "medecin-0002";
    public static final String SUB_PATIENT = "patient-0001";

    private Jetons() {
    }

    public static RequestPostProcessor admin() {
        return jeton(SUB_ADMIN, "ADMIN");
    }

    public static RequestPostProcessor medecin() {
        return jeton(SUB_MEDECIN, "MEDECIN");
    }

    public static RequestPostProcessor autreMedecin() {
        return jeton(SUB_AUTRE_MEDECIN, "MEDECIN");
    }

    public static RequestPostProcessor patient() {
        return jeton(SUB_PATIENT, "PATIENT");
    }

    public static RequestPostProcessor serviceRendezVous() {
        return jeton("service-account-rendezvous-service", "SERVICE");
    }

    public static RequestPostProcessor jeton(String sub, String... roles) {
        return jwt().jwt(j -> j.subject(sub).claim("preferred_username", sub))
                .authorities(Arrays.stream(roles).<GrantedAuthority>map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList());
    }
}
