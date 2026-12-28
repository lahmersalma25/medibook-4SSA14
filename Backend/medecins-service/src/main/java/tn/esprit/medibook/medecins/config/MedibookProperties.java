package tn.esprit.medibook.medecins.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Paramètres métier externalisés (surchargés par le Config Server).
 * <p>
 * Classe mutable (et non record) : c'est indispensable pour que POST /actuator/refresh re-lie les nouvelles
 * valeurs à chaud — Spring Cloud ne peut pas re-lier un bean @ConfigurationProperties immuable.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "medibook")
public class MedibookProperties {

    private Utilisateurs utilisateurs = new Utilisateurs();
    private Disponibilites disponibilites = new Disponibilites();
    private Demo demo = new Demo();

    /** verificationActive : contrôle du compte via le microservice Utilisateurs (OpenFeign) à la création. */
    @Getter
    @Setter
    public static class Utilisateurs {
        private boolean verificationActive = true;
    }

    @Getter
    @Setter
    public static class Disponibilites {
        private int periodeMaxJours = 92;
        private int creneauxMaxParLot = 500;
    }

    @Getter
    @Setter
    public static class Demo {
        private boolean enabled;
    }
}
