package tn.esprit.medibook.medecins.client;

import feign.RequestInterceptor;
import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import tn.esprit.medibook.medecins.config.CorrelationId;
import tn.esprit.medibook.medecins.security.UtilisateurCourant;

/**
 * Propagation du contexte dans les appels sortants :
 * relais du jeton (le service appelé revalide lui-même le JWT) et de l'identifiant de corrélation.
 */
@Configuration
public class FeignConfig {

    @Bean
    RequestInterceptor propagationContexteInterceptor(UtilisateurCourant utilisateurCourant) {
        return template -> {
            utilisateurCourant.jetonBrut()
                    .ifPresent(jeton -> template.header(HttpHeaders.AUTHORIZATION, "Bearer " + jeton));
            String correlation = MDC.get(CorrelationId.MDC_KEY);
            if (correlation != null) {
                template.header(CorrelationId.HEADER, correlation);
            }
        };
    }
}
