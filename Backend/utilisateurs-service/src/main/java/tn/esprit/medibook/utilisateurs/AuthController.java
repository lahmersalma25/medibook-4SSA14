package tn.esprit.medibook.utilisateurs;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@SecurityRequirements
@Tag(name = "Authentification", description = "Inscription et jetons Keycloak ; accès sans jeton")
public class AuthController {

    private final UtilisateurService service;
    private final KeycloakClient keycloak;

    public AuthController(UtilisateurService service, KeycloakClient keycloak) {
        this.service = service;
        this.keycloak = keycloak;
    }

    @PostMapping("/inscription")
    @Operation(summary = "S'inscrire comme patient", description = "Public. Le rôle est toujours PATIENT : un autre rôle ne peut être donné que par un administrateur.")
    @ApiResponse(responseCode = "201", description = "Compte créé")
    @ApiResponse(responseCode = "409", description = "Email déjà utilisé")
    @ApiResponse(responseCode = "503", description = "Service d'authentification indisponible")
    @ResponseStatus(HttpStatus.CREATED)
    Dto.UtilisateurVue inscrire(@Valid @RequestBody Dto.Inscription corps) {
        return Dto.UtilisateurVue.de(service.inscrire(corps));
    }

    @PostMapping("/connexion")
    @Operation(summary = "Obtenir un jeton", description = "Public. Copier access_token dans le bouton Authorize de Swagger pour tester les autres opérations.")
    @ApiResponse(responseCode = "200", description = "Jetons délivrés par Keycloak")
    @ApiResponse(responseCode = "401", description = "Identifiants invalides ou compte désactivé")
    @ApiResponse(responseCode = "503", description = "Service d'authentification indisponible")
    Dto.Jetons connecter(@Valid @RequestBody Dto.Connexion corps) {
        return keycloak.connecter(corps.email(), corps.motDePasse());
    }

    @PostMapping("/rafraichir")
    @Operation(summary = "Renouveler le jeton", description = "Public. Échange le refresh_token contre de nouveaux jetons.")
    @ApiResponse(responseCode = "200", description = "Nouveaux jetons")
    @ApiResponse(responseCode = "401", description = "Jeton de rafraîchissement expiré ou invalide")
    @ApiResponse(responseCode = "503", description = "Service d'authentification indisponible")
    Dto.Jetons rafraichir(@Valid @RequestBody Dto.Rafraichissement corps) {
        return keycloak.rafraichir(corps.refreshToken());
    }

    @PostMapping("/deconnexion")
    @Operation(summary = "Se déconnecter", description = "Public. Ferme la session Keycloak ; sans effet si elle est déjà terminée.")
    @ApiResponse(responseCode = "204", description = "Session fermée")
    @ApiResponse(responseCode = "503", description = "Service d'authentification indisponible")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deconnecter(@Valid @RequestBody Dto.Rafraichissement corps) {
        keycloak.deconnecter(corps.refreshToken());
    }
}
