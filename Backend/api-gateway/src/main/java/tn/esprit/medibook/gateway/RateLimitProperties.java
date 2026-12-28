package tn.esprit.medibook.gateway;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Map;

/**
 * Limites de débit par profil client (rôle Keycloak) : seau à jetons de « capacite » jetons,
 * rechargé de « rechargeParSeconde » jetons par seconde. Une requête consomme un jeton.
 */
@ConfigurationProperties(prefix = "medibook.rate-limit")
public record RateLimitProperties(boolean enabled, Limite defaut, Map<String, Limite> profils) {

    public RateLimitProperties {
        defaut = defaut == null ? new Limite(10, 2) : defaut;
        profils = profils == null ? Map.of() : profils;
    }

    public Limite pour(String profil) {
        return profils.getOrDefault(profil, defaut);
    }

    public record Limite(int capacite, double rechargeParSeconde) {
    }
}
