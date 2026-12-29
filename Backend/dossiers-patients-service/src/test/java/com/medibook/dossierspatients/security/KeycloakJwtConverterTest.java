package com.medibook.dossierspatients.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Test unitaire : lecture des rôles Keycloak (realm_access.roles) depuis un jeton fictif. */
class KeycloakJwtConverterTest {

    private final KeycloakJwtConverter converter = new KeycloakJwtConverter();

    private static Jwt jwt(Map<String, Object> claims) {
        Jwt.Builder b = Jwt.withTokenValue("jeton-fictif").header("alg", "RS256")
                .subject("sub-fictif").issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(300));
        claims.forEach(b::claim);
        return b.build();
    }

    @Test
    void rolesRealm_deviennentDesRolesSpring() {
        var auth = converter.convert(jwt(Map.of(
                "preferred_username", "medecin.test",
                "realm_access", Map.of("roles", List.of("MEDECIN", "offline_access")))));
        assertThat(auth.getName()).isEqualTo("medecin.test");
        assertThat(auth.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder("ROLE_MEDECIN", "ROLE_offline_access");
    }

    @Test
    void sansRealmAccess_aucunRole() {
        var auth = converter.convert(jwt(Map.of("scope", "openid")));
        assertThat(auth.getAuthorities()).isEmpty();
        assertThat(auth.getName()).isEqualTo("sub-fictif");
    }
}
