package tn.esprit.medibook.medecins;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.environment.EnvironmentChangeEvent;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tn.esprit.medibook.medecins.config.MedibookProperties;
import tn.esprit.medibook.medecins.support.IntegrationTest;

import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Configuration centralisée modifiable à chaud : quand le Config Server publie une nouvelle valeur et qu'on appelle
 * POST /actuator/refresh, Spring Cloud émet un EnvironmentChangeEvent et re-lie les @ConfigurationProperties
 * sans redémarrer le service.
 */
@DirtiesContext
class ConfigurationRefreshTest extends IntegrationTest {

    @Autowired
    ConfigurableEnvironment environment;
    @Autowired
    ApplicationContext context;
    @Autowired
    MedibookProperties proprietes;
    @MockitoBean
    RabbitTemplate rabbitTemplate;

    @Test
    void lesParametresMetierSontRelusSansRedemarrage() {
        assertThat(proprietes.getDisponibilites().getPeriodeMaxJours()).isEqualTo(92);

        environment.getPropertySources().addFirst(new MapPropertySource("config-server-simule",
                Map.of("medibook.disponibilites.periode-max-jours", "14",
                        "medibook.utilisateurs.verification-active", "true")));
        context.publishEvent(new EnvironmentChangeEvent(context,
                Set.of("medibook.disponibilites.periode-max-jours", "medibook.utilisateurs.verification-active")));

        assertThat(proprietes.getDisponibilites().getPeriodeMaxJours()).isEqualTo(14);
        assertThat(proprietes.getUtilisateurs().isVerificationActive()).isTrue();
    }
}
