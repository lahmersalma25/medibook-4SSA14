package tn.esprit.medibook.utilisateurs;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Objets échangés par l'API REST. */
public final class Dto {

    private static final String TELEPHONE = "^\\+?[0-9]{8,15}$";

    private Dto() {}

    public record Inscription(
            @NotBlank @Size(max = 80) String nom,
            @NotBlank @Size(max = 80) String prenom,
            @NotBlank @Email @Size(max = 160) String email,
            @Pattern(regexp = TELEPHONE, message = "numéro de téléphone invalide") String telephone,
            @NotBlank @Size(min = 8, max = 100) String motDePasse) {}

    /** Création par un administrateur : le rôle est choisi. */
    public record Creation(
            @NotBlank @Size(max = 80) String nom,
            @NotBlank @Size(max = 80) String prenom,
            @NotBlank @Email @Size(max = 160) String email,
            @Pattern(regexp = TELEPHONE, message = "numéro de téléphone invalide") String telephone,
            @NotBlank @Size(min = 8, max = 100) String motDePasse,
            @NotNull Role role) {}

    public record Modification(
            @NotBlank @Size(max = 80) String nom,
            @NotBlank @Size(max = 80) String prenom,
            @Pattern(regexp = TELEPHONE, message = "numéro de téléphone invalide") String telephone) {}

    public record ChangementStatut(@NotNull Boolean actif) {}

    public record ChangementRole(@NotNull Role role) {}

    public record Connexion(@NotBlank String email, @NotBlank String motDePasse) {}

    public record Rafraichissement(@NotBlank String refreshToken) {}

    public record Jetons(
            @JsonProperty("access_token") String accessToken,
            @JsonProperty("refresh_token") String refreshToken,
            @JsonProperty("expires_in") long expiresIn,
            @JsonProperty("token_type") String tokenType) {}

    /** {@code role} est lu par dossiers-patients-service, {@code roles} par medecins-service. */
    public record UtilisateurVue(Long id, UUID keycloakId, String nom, String prenom, String email, String telephone,
                                 Role role, List<Role> roles, boolean actif, Instant dateCreation) {
        static UtilisateurVue de(Utilisateur u) {
            return new UtilisateurVue(u.getId(), u.getKeycloakId(), u.getNom(), u.getPrenom(), u.getEmail(), u.getTelephone(),
                    u.getRole(), List.of(u.getRole()), u.isActif(), u.getDateCreation());
        }
    }
}
