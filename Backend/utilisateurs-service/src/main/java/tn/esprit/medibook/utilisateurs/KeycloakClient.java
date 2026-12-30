package tn.esprit.medibook.utilisateurs;

import java.net.URI;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.ClientHttpRequestFactorySettings;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

/** Accès à Keycloak : connexion des utilisateurs et administration des comptes. */
@Component
public class KeycloakClient {

    record RoleKeycloak(String id, String name) {}

    private final RestClient http;
    private final KeycloakProperties config;

    public KeycloakClient(RestClient.Builder builder, KeycloakProperties config) {
        this.config = config;
        // Le client JDK est nécessaire car HttpURLConnection gère mal les réponses 401.
        this.http = builder.baseUrl(config.url())
                .requestFactory(ClientHttpRequestFactoryBuilder.jdk().build(ClientHttpRequestFactorySettings.defaults()
                        .withConnectTimeout(Duration.ofSeconds(2)).withReadTimeout(Duration.ofSeconds(5))))
                .build();
    }

    // --- Connexion ---------------------------------------------------------------------------

    public Dto.Jetons connecter(String email, String motDePasse) {
        return demanderJetons(Map.of("grant_type", "password", "client_id", config.clientApp(),
                "username", email, "password", motDePasse));
    }

    public Dto.Jetons rafraichir(String refreshToken) {
        return demanderJetons(Map.of("grant_type", "refresh_token", "client_id", config.clientApp(),
                "refresh_token", refreshToken));
    }

    public void deconnecter(String refreshToken) {
        try {
            http.post().uri("/realms/{r}/protocol/openid-connect/logout", config.realm())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(formulaire(Map.of("client_id", config.clientApp(), "refresh_token", refreshToken)))
                    .retrieve().toBodilessEntity();
        } catch (HttpClientErrorException.BadRequest e) {
            // Jeton déjà expiré : la session est de toute façon terminée.
        }
    }

    private Dto.Jetons demanderJetons(Map<String, String> champs) {
        try {
            return http.post().uri("/realms/{r}/protocol/openid-connect/token", config.realm())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(formulaire(champs)).retrieve().body(Dto.Jetons.class);
        } catch (HttpClientErrorException.BadRequest | HttpClientErrorException.Unauthorized e) {
            // Même message dans tous les cas pour ne pas révéler si un compte existe ou est désactivé.
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Identifiants ou jeton invalides");
        }
    }

    // --- Administration ----------------------------------------------------------------------

    /** Le numéro MediBook devient l'attribut utilisateur_id, que Keycloak recopie dans le jeton. */
    public UUID creer(Dto.Creation c, Long numero) {
        Map<String, Object> corps = Map.of(
                "username", c.email(), "email", c.email(), "firstName", c.prenom(), "lastName", c.nom(),
                "enabled", true, "emailVerified", true, "attributes", attributs(numero),
                "credentials", List.of(Map.of("type", "password", "value", c.motDePasse(), "temporary", false)));
        URI position;
        try {
            position = admin(HttpMethod.POST, "/users").body(corps).retrieve().toBodilessEntity()
                    .getHeaders().getLocation();
        } catch (HttpClientErrorException.Conflict e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cet email est déjà utilisé");
        }
        String chemin = position.getPath();
        UUID id = UUID.fromString(chemin.substring(chemin.lastIndexOf('/') + 1));
        try {
            definirRole(id, c.role());
        } catch (RuntimeException e) {
            supprimer(id);
            throw e;
        }
        return id;
    }

    public void modifier(Utilisateur u, String nom, String prenom, boolean actif) {
        UUID id = u.getKeycloakId();
        admin(HttpMethod.PUT, "/users/" + id)
                .body(Map.of("firstName", prenom, "lastName", nom, "email", u.getEmail(), "enabled", actif,
                        "attributes", attributs(u.getId())))
                .retrieve().toBodilessEntity();
        if (!actif) {
            fermerSessions(id);
        }
    }

    private static Map<String, List<String>> attributs(Long numero) {
        return Map.of("utilisateur_id", List.of(numero.toString()));
    }

    /** Remplace le rôle MediBook actuel par le nouveau. */
    public void definirRole(UUID id, Role role) {
        String chemin = "/users/" + id + "/role-mappings/realm";
        List<String> rolesMediBook = Arrays.stream(Role.values()).map(Enum::name).toList();
        List<RoleKeycloak> anciens = Arrays.stream(admin(HttpMethod.GET, chemin).retrieve().body(RoleKeycloak[].class))
                .filter(r -> rolesMediBook.contains(r.name()) && !r.name().equals(role.name())).toList();
        RoleKeycloak nouveau = admin(HttpMethod.GET, "/roles/" + role).retrieve().body(RoleKeycloak.class);
        if (!anciens.isEmpty()) {
            admin(HttpMethod.DELETE, chemin).body(anciens).retrieve().toBodilessEntity();
        }
        admin(HttpMethod.POST, chemin).body(List.of(nouveau)).retrieve().toBodilessEntity();
    }

    public void fermerSessions(UUID id) {
        admin(HttpMethod.POST, "/users/" + id + "/logout").retrieve().toBodilessEntity();
    }

    public void supprimer(UUID id) {
        try {
            admin(HttpMethod.DELETE, "/users/" + id).retrieve().toBodilessEntity();
        } catch (HttpClientErrorException.NotFound e) {
            // Déjà supprimé : le résultat voulu est atteint.
        }
    }

    private RestClient.RequestBodySpec admin(HttpMethod methode, String chemin) {
        String jeton = http.post().uri("/realms/{r}/protocol/openid-connect/token", config.realm())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(formulaire(Map.of("grant_type", "client_credentials", "client_id", config.clientAdmin(),
                        "client_secret", config.clientAdminSecret())))
                .retrieve().body(Dto.Jetons.class).accessToken();
        return http.method(methode).uri("/admin/realms/" + config.realm() + chemin)
                .headers(h -> h.setBearerAuth(jeton)).contentType(MediaType.APPLICATION_JSON);
    }

    private static MultiValueMap<String, String> formulaire(Map<String, String> champs) {
        MultiValueMap<String, String> f = new LinkedMultiValueMap<>();
        champs.forEach(f::add);
        return f;
    }
}
