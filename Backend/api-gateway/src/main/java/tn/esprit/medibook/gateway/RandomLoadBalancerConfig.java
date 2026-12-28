package tn.esprit.medibook.gateway;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.cloud.loadbalancer.core.RandomLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ReactorLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * Atelier API Gateway, question 3 : Round Robin est l'algorithme par défaut de Spring Cloud LoadBalancer ;
 * avec medibook.loadbalancer.random=true, la Gateway choisit au hasard parmi les instances de
 * medecins-service uniquement (les autres services restent en Round Robin).
 * Pour l'observer : docker compose up -d --scale medecins-service=2 et
 * logging.level.org.springframework.cloud.gateway=DEBUG.
 */
@Configuration
@ConditionalOnProperty(name = "medibook.loadbalancer.random", havingValue = "true")
@LoadBalancerClient(name = "medecins-service", configuration = RandomLoadBalancerConfig.RandomConfig.class)
public class RandomLoadBalancerConfig {

    /** Pas de @Configuration : cette classe ne doit être chargée que dans le contexte du client medecins-service. */
    static class RandomConfig {
        @Bean
        ReactorLoadBalancer<ServiceInstance> randomLoadBalancer(Environment environment,
                                                                LoadBalancerClientFactory factory) {
            String nom = environment.getProperty(LoadBalancerClientFactory.PROPERTY_NAME);
            return new RandomLoadBalancer(factory.getLazyProvider(nom, ServiceInstanceListSupplier.class), nom);
        }
    }
}
