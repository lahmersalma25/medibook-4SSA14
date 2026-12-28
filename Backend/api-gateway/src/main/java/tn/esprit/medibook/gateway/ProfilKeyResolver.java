package tn.esprit.medibook.gateway;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Clé de limitation « PROFIL:utilisateur » : le profil est le rôle le plus large du jeton
 * (SERVICE > ADMIN > MEDECIN > PATIENT), l'utilisateur est le subject du JWT. Sans authentification : « ANONYME:ip ».
 */
public class ProfilKeyResolver implements KeyResolver {

    static final List<String> PRIORITE = List.of("SERVICE", "ADMIN", "MEDECIN", "PATIENT");

    @Override
    public Mono<String> resolve(ServerWebExchange exchange) {
        return exchange.getPrincipal()
                .filter(Authentication.class::isInstance)
                .cast(Authentication.class)
                .map(auth -> profil(auth) + ":" + auth.getName())
                .switchIfEmpty(Mono.fromSupplier(() -> "ANONYME:" + Optional.ofNullable(exchange.getRequest().getRemoteAddress())
                        .map(InetSocketAddress::getHostString).orElse("inconnu")));
    }

    static String profil(Authentication auth) {
        Set<String> roles = auth.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                .map(a -> a.startsWith("ROLE_") ? a.substring(5) : a).collect(Collectors.toSet());
        return PRIORITE.stream().filter(roles::contains).findFirst().orElse("AUTHENTIFIE");
    }
}
