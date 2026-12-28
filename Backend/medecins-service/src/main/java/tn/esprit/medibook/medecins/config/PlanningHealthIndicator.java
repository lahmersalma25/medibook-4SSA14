package tn.esprit.medibook.medecins.config;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;
import tn.esprit.medibook.medecins.domain.StatutDisponibilite;
import tn.esprit.medibook.medecins.repository.DisponibiliteRepository;
import tn.esprit.medibook.medecins.repository.MedecinRepository;

/**
 * HealthIndicator métier : visible dans /actuator/health (composant "planning")
 * et remonté à Eureka grâce à eureka.client.healthcheck.enabled=true.
 */
@Component("planning")
@RequiredArgsConstructor
public class PlanningHealthIndicator implements HealthIndicator {

    private final MedecinRepository medecinRepository;
    private final DisponibiliteRepository disponibiliteRepository;

    @Override
    public Health health() {
        try {
            return Health.up()
                    .withDetail("medecinsActifs", medecinRepository.countByActifTrue())
                    .withDetail("creneauxLibres", disponibiliteRepository.countByStatut(StatutDisponibilite.LIBRE))
                    .withDetail("creneauxReserves", disponibiliteRepository.countByStatut(StatutDisponibilite.RESERVEE))
                    .build();
        } catch (RuntimeException e) {
            return Health.down().withDetail("erreur", "planning inaccessible").build();
        }
    }
}
