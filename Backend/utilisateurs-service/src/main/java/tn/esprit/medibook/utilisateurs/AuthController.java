package tn.esprit.medibook.utilisateurs;

import io.swagger.v3.oas.annotations.security.SecurityRequirements;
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
public class AuthController {

    private final UtilisateurService service;
    private final KeycloakClient keycloak;

    public AuthController(UtilisateurService service, KeycloakClient keycloak) {
        this.service = service;
        this.keycloak = keycloak;
    }

    @PostMapping("/inscription")
    @ResponseStatus(HttpStatus.CREATED)
    Dto.UtilisateurVue inscrire(@Valid @RequestBody Dto.Inscription corps) {
        return Dto.UtilisateurVue.de(service.inscrire(corps));
    }

    @PostMapping("/connexion")
    Dto.Jetons connecter(@Valid @RequestBody Dto.Connexion corps) {
        return keycloak.connecter(corps.email(), corps.motDePasse());
    }

    @PostMapping("/rafraichir")
    Dto.Jetons rafraichir(@Valid @RequestBody Dto.Rafraichissement corps) {
        return keycloak.rafraichir(corps.refreshToken());
    }

    @PostMapping("/deconnexion")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deconnecter(@Valid @RequestBody Dto.Rafraichissement corps) {
        keycloak.deconnecter(corps.refreshToken());
    }
}
