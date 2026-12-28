package tn.esprit.medibook.gateway;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;

/** Ajoute un X-Correlation-Id à chaque requête entrante et journalise le routage. */
@Slf4j
@Component
public class CorrelationIdFilter implements GlobalFilter, Ordered {

    public static final String HEADER = "X-Correlation-Id";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String id = exchange.getRequest().getHeaders().getFirst(HEADER);
        String correlation = (id == null || id.isBlank()) ? UUID.randomUUID().toString() : id;
        ServerWebExchange marque = exchange.mutate()
                .request(r -> r.headers(h -> h.set(HEADER, correlation))).build();
        // au moment de l'envoi : remplace l'en-tête recopié du microservice (une seule valeur)
        marque.getResponse().beforeCommit(() -> {
            marque.getResponse().getHeaders().set(HEADER, correlation);
            return Mono.empty();
        });
        long debut = System.currentTimeMillis();
        return chain.filter(marque).doFinally(s -> log.info("[{}] {} {} -> {} ({} ms)", correlation,
                exchange.getRequest().getMethod(), exchange.getRequest().getPath(),
                marque.getResponse().getStatusCode(), System.currentTimeMillis() - debut));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
