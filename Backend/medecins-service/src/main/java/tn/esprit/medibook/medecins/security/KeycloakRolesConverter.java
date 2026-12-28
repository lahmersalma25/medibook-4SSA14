package tn.esprit.medibook.medecins.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.*;

/**
 * Spring ne lit pas tout seul les rôles Keycloak : ce convertisseur transforme
 * {@code realm_access.roles} et {@code resource_access.<client>.roles} en autorités {@code ROLE_<ROLE>}
 * (ex. "medecin" -> ROLE_MEDECIN), comme vu dans l'atelier Keycloak.
 */
public class KeycloakRolesConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {
        Set<String> roles = new HashSet<>();
        Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
        if (realmAccess != null && realmAccess.get("roles") instanceof Collection<?> r) {
            r.forEach(role -> roles.add(String.valueOf(role)));
        }
        Map<String, Object> resourceAccess = jwt.getClaimAsMap("resource_access");
        if (resourceAccess != null) {
            resourceAccess.values().forEach(client -> {
                if (client instanceof Map<?, ?> c && c.get("roles") instanceof Collection<?> r) {
                    r.forEach(role -> roles.add(String.valueOf(role)));
                }
            });
        }
        List<GrantedAuthority> autorites = new ArrayList<>();
        roles.forEach(role -> autorites.add(new SimpleGrantedAuthority("ROLE_" + role.toUpperCase(Locale.ROOT))));
        return autorites;
    }
}
