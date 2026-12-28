package tn.esprit.medibook.gateway;

import org.springframework.cloud.gateway.filter.ratelimit.RateLimiter;
import reactor.core.publisher.Mono;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

/**
 * Rate limiting différencié selon le profil client (chapitre 5, bonnes pratiques) — algorithme du seau à jetons.
 * <p>
 * La clé fournie par {@link ProfilKeyResolver} est « PROFIL:identifiant » : chaque utilisateur a son propre seau,
 * dimensionné selon son rôle (un compte de service a plus de débit qu'un patient). Une requête refusée reçoit
 * 429 Too Many Requests avec Retry-After et les en-têtes X-RateLimit-*.
 * <p>
 * Les compteurs sont en mémoire : adapté à une seule instance de Gateway (cas du docker-compose). Avec plusieurs
 * instances, il faut des compteurs partagés : RedisRateLimiter de Spring Cloud Gateway.
 */
public class ProfilRateLimiter implements RateLimiter<Object> {

    static final String REMAINING = "X-RateLimit-Remaining";
    static final String CAPACITY = "X-RateLimit-Burst-Capacity";
    static final String REPLENISH = "X-RateLimit-Replenish-Rate";

    private static final long PURGE_NANOS = TimeUnit.MINUTES.toNanos(10);

    private final RateLimitProperties proprietes;
    private final LongSupplier horloge;
    private final Map<String, Seau> seaux = new ConcurrentHashMap<>();
    private volatile long dernierePurge;

    public ProfilRateLimiter(RateLimitProperties proprietes) {
        this(proprietes, System::nanoTime);
    }

    ProfilRateLimiter(RateLimitProperties proprietes, LongSupplier horloge) {
        this.proprietes = proprietes;
        this.horloge = horloge;
        this.dernierePurge = horloge.getAsLong();
    }

    @Override
    public Mono<Response> isAllowed(String routeId, String cle) {
        if (!proprietes.enabled()) {
            return Mono.just(new Response(true, Map.of()));
        }
        String profil = cle.contains(":") ? cle.substring(0, cle.indexOf(':')) : "ANONYME";
        RateLimitProperties.Limite limite = proprietes.pour(profil);
        long maintenant = horloge.getAsLong();
        purger(maintenant);
        Seau seau = seaux.computeIfAbsent(routeId + "|" + cle, k -> new Seau(limite.capacite(), maintenant));
        boolean autorise;
        long restants;
        synchronized (seau) {
            double ecoule = (maintenant - seau.derniereRecharge) / 1e9;
            seau.jetons = Math.min(limite.capacite(), seau.jetons + ecoule * limite.rechargeParSeconde());
            seau.derniereRecharge = maintenant;
            seau.dernierUsage = maintenant;
            autorise = seau.jetons >= 1;
            if (autorise) {
                seau.jetons -= 1;
            }
            restants = (long) Math.floor(seau.jetons);
        }
        Map<String, String> entetes = new LinkedHashMap<>();
        entetes.put(REMAINING, String.valueOf(restants));
        entetes.put(CAPACITY, String.valueOf(limite.capacite()));
        entetes.put(REPLENISH, String.valueOf(limite.rechargeParSeconde()));
        if (!autorise) {
            entetes.put("Retry-After", String.valueOf((long) Math.ceil(1 / Math.max(limite.rechargeParSeconde(), 0.001))));
        }
        return Mono.just(new Response(autorise, entetes));
    }

    /** Supprime les seaux inutilisés depuis 10 minutes (pas de fuite mémoire). */
    private void purger(long maintenant) {
        if (maintenant - dernierePurge > PURGE_NANOS) {
            dernierePurge = maintenant;
            seaux.entrySet().removeIf(e -> maintenant - e.getValue().dernierUsage > PURGE_NANOS);
        }
    }

    int nombreDeSeaux() {
        return seaux.size();
    }

    @Override
    public Map<String, Object> getConfig() {
        return Map.of();
    }

    @Override
    public Class<Object> getConfigClass() {
        return Object.class;
    }

    @Override
    public Object newConfig() {
        return new Object();
    }

    private static final class Seau {
        double jetons;
        long derniereRecharge;
        long dernierUsage;

        Seau(double jetons, long maintenant) {
            this.jetons = jetons;
            this.derniereRecharge = maintenant;
            this.dernierUsage = maintenant;
        }
    }
}
