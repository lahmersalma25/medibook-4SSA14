package tn.esprit.medibook.medecins.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Accès à l'identité portée par le JWT de la requête en cours. */
@Component
public class UtilisateurCourant {

    public Optional<String> subject() {
        return jwt().map(Jwt::getSubject);
    }

    public Optional<String> jetonBrut() {
        return jwt().map(Jwt::getTokenValue);
    }

    public boolean aLeRole(String role) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_" + role));
    }

    public boolean estAdmin() {
        return aLeRole(Roles.ADMIN);
    }

    public boolean estService() {
        return aLeRole(Roles.SERVICE);
    }

    private Optional<Jwt> jwt() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken token) {
            return Optional.of(token.getToken());
        }
        return Optional.empty();
    }
}
