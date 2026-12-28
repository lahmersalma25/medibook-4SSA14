package tn.esprit.medibook.medecins.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

/**
 * Vue locale (anti-corruption) du compte exposé par le microservice Utilisateurs :
 * on ne lit que les champs utiles, les autres sont ignorés.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record UtilisateurDto(String id, String email, String nom, String prenom, List<String> roles, Boolean actif) {

    public boolean aLeRole(String role) {
        return roles != null && roles.stream().anyMatch(r -> r.equalsIgnoreCase(role));
    }

    public boolean estActif() {
        return actif == null || actif;
    }
}
