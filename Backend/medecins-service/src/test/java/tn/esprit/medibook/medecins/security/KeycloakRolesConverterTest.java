package tn.esprit.medibook.medecins.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class KeycloakRolesConverterTest {

    @Test
    void lesRolesDuRealmEtDesClientsDeviennentDesAutorites() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "RS256").subject("u")
                .claim("realm_access", Map.of("roles", List.of("medecin", "default-roles-medibook")))
                .claim("resource_access", Map.of("api-gateway", Map.of("roles", List.of("admin"))))
                .build();

        assertThat(new KeycloakRolesConverter().convert(jwt)).extracting(GrantedAuthority::getAuthority)
                .contains("ROLE_MEDECIN", "ROLE_ADMIN", "ROLE_DEFAULT-ROLES-MEDIBOOK");
    }

    @Test
    void jetonSansRole_aucuneAutorite() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "RS256").subject("service-account").build();
        assertThat(new KeycloakRolesConverter().convert(jwt)).isEmpty();
    }
}
