package tn.esprit.medibook.gateway;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

/**
 * Routage dynamique : l'URI lb://nom-logique est résolue via Eureka et répartie (Round Robin)
 * par Spring Cloud LoadBalancer. Route = Predicate(s) + Filter(s) + URI.
 */
@Configuration
public class RoutesConfig {

    @Bean
    RouteLocator medibookRoutes(RouteLocatorBuilder builder, ProfilRateLimiter rateLimiter, ProfilKeyResolver keyResolver) {
        return builder.routes()
                // ---- microservice Médecins et Disponibilités
                .route("medecins-service", r -> r
                        .path("/api/medecins/**", "/api/specialites/**", "/api/disponibilites/**")
                        .filters(f -> f
                                // 1) limitation de débit par profil (429 si dépassée), 2) circuit breaker, 3) retry des GET
                                .requestRateLimiter(rl -> rl.setRateLimiter(rateLimiter).setKeyResolver(keyResolver))
                                .circuitBreaker(cb -> cb.setName("medecinsCB").setFallbackUri("forward:/fallback/medecins-service"))
                                .retry(retry -> retry.setRetries(2).setMethods(HttpMethod.GET)))
                        .uri("lb://medecins-service"))
                // ---- documentation OpenAPI agrégée
                .route("medecins-service-docs", r -> r
                        .path("/medecins-service/v3/api-docs")
                        .filters(f -> f.rewritePath("/medecins-service/(?<chemin>.*)", "/${chemin}"))
                        .uri("lb://medecins-service"))
                // ---- microservice Dossiers patients (dossiers + consultations)
                .route("dossiers-patients-service", r -> r
                        .path("/api/dossiers-patients/**", "/api/consultations/**")
                        .filters(f -> f
                                .requestRateLimiter(rl -> rl.setRateLimiter(rateLimiter).setKeyResolver(keyResolver))
                                .circuitBreaker(cb -> cb.setName("dossiersCB").setFallbackUri("forward:/fallback/dossiers-patients-service"))
                                .retry(retry -> retry.setRetries(2).setMethods(HttpMethod.GET)))
                        .uri("lb://dossiers-patients-service"))
                .route("dossiers-patients-service-docs", r -> r
                        .path("/dossiers-patients-service/v3/api-docs")
                        .filters(f -> f.rewritePath("/dossiers-patients-service/(?<chemin>.*)", "/${chemin}"))
                        .uri("lb://dossiers-patients-service"))
                // ---- microservice Gestion des Utilisateurs (comptes + authentification)
                .route("utilisateurs-service", r -> r
                        .path("/api/utilisateurs/**", "/api/auth/**")
                        .filters(f -> f
                                .requestRateLimiter(rl -> rl.setRateLimiter(rateLimiter).setKeyResolver(keyResolver))
                                .circuitBreaker(cb -> cb.setName("utilisateursCB").setFallbackUri("forward:/fallback/utilisateurs-service"))
                                .retry(retry -> retry.setRetries(2).setMethods(HttpMethod.GET)))
                        .uri("lb://utilisateurs-service"))
                .route("utilisateurs-service-docs", r -> r
                        .path("/utilisateurs-service/v3/api-docs")
                        .filters(f -> f.rewritePath("/utilisateurs-service/(?<chemin>.*)", "/${chemin}"))
                        .uri("lb://utilisateurs-service"))
                // ---- microservices des autres membres de l'équipe (routes prêtes pour l'intégration)
                .route("rendezvous-service", r -> r.path("/api/rendezvous/**")
                        .filters(f -> f.circuitBreaker(cb -> cb.setName("rendezvousCB")
                                .setFallbackUri("forward:/fallback/rendezvous-service")))
                        .uri("lb://rendezvous-service"))
                .route("rendezvous-service-docs", r -> r
                        .path("/rendezvous-service/v3/api-docs")
                        .filters(f -> f.rewritePath("/rendezvous-service/(?<chemin>.*)", "/${chemin}"))
                        .uri("lb://rendezvous-service"))
                // ---- microservice partagé : indicateurs et aide à la décision
                .route("analytique-service", r -> r
                        .path("/api/analytique/**")
                        .filters(f -> f
                                .requestRateLimiter(rl -> rl.setRateLimiter(rateLimiter).setKeyResolver(keyResolver))
                                .circuitBreaker(cb -> cb.setName("analytiqueCB").setFallbackUri("forward:/fallback/analytique-service"))
                                .retry(retry -> retry.setRetries(2).setMethods(HttpMethod.GET)))
                        .uri("lb://analytique-service"))
                .route("analytique-service-docs", r -> r
                        .path("/analytique-service/v3/api-docs")
                        .filters(f -> f.rewritePath("/analytique-service/(?<chemin>.*)", "/${chemin}"))
                        .uri("lb://analytique-service"))
                .route("notifications-service", r -> r.path("/api/notifications/**").uri("lb://notifications-service"))
                .build();
    }
}
