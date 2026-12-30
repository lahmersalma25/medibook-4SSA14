package tn.esprit.medibook.utilisateurs;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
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
            @Schema(example = "Gharbi") @NotBlank @Size(max = 80) String nom,
            @Schema(example = "Nour") @NotBlank @Size(max = 80) String prenom,
            @Schema(example = "nour.gharbi@medibook.tn") @NotBlank @Email @Size(max = 160) String email,
            @Schema(example = "+21698123456")
            @Pattern(regexp = TELEPHONE, message = "numéro de téléphone invalide") String telephone,
            @Schema(example = "Patient123!") @NotBlank @Size(min = 8, max = 100) String motDePasse) {}

    /** Création par un administrateur : le rôle est choisi. */
    public record Creation(
            @Schema(example = "Gharbi") @NotBlank @Size(max = 80) String nom,
            @Schema(example = "Nour") @NotBlank @Size(max = 80) String prenom,
            @Schema(example = "nour.gharbi@medibook.tn") @NotBlank @Email @Size(max = 160) String email,
            @Schema(example = "+21698123456")
            @Pattern(regexp = TELEPHONE, message = "numéro de téléphone invalide") String telephone,
            @Schema(example = "Patient123!") @NotBlank @Size(min = 8, max = 100) String motDePasse,
            @Schema(example = "MEDECIN") @NotNull Role role) {}

    public record Modification(
            @Schema(example = "Gharbi") @NotBlank @Size(max = 80) String nom,
            @Schema(example = "Nour") @NotBlank @Size(max = 80) String prenom,
            @Schema(example = "+21698123456")
            @Pattern(regexp = TELEPHONE, message = "numéro de téléphone invalide") String telephone) {}

    public record ChangementStatut(@Schema(example = "false") @NotNull Boolean actif) {}

    public record ChangementRole(@Schema(example = "MEDECIN") @NotNull Role role) {}

    public record Connexion(@Schema(example = "patient1") @NotBlank String email, @Schema(example = "password") @NotBlank String motDePasse) {}

    public record Rafraichissement(@NotBlank String refreshToken) {}

    public record Jetons(
            @JsonProperty("access_token") String accessToken,
            @JsonProperty("refresh_token") String refreshToken,
            @JsonProperty("expires_in") long expiresIn,
            @JsonProperty("token_type") String tokenType) {}

    /** {@code role} est lu par dossiers-patients-service, {@code roles} par medecins-service. */
    public record UtilisateurVue(
            @Schema(description = "Numéro MediBook, repris dans le jeton (utilisateur_id)", example = "501") Long id,
            @Schema(description = "Identifiant Keycloak (sub du jeton)", example = "a1000000-0000-4000-8000-000000000501") UUID keycloakId,
            @Schema(example = "Mansour") String nom, @Schema(example = "Lina") String prenom,
            @Schema(example = "patient1@medibook.tn") String email, @Schema(example = "+21698123456") String telephone,
            Role role, List<Role> roles,
            @Schema(description = "false : connexion refusée") boolean actif, Instant dateCreation) {
        static UtilisateurVue de(Utilisateur u) {
            return new UtilisateurVue(u.getId(), u.getKeycloakId(), u.getNom(), u.getPrenom(), u.getEmail(), u.getTelephone(),
                    u.getRole(), List.of(u.getRole()), u.isActif(), u.getDateCreation());
        }
    }
}
