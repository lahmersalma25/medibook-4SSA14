package tn.esprit.medibook.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;

import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

/** Seau à jetons avec une horloge contrôlée : rafale, recharge, isolation par utilisateur et par profil. */
class ProfilRateLimiterTest {

    private final AtomicLong nanos = new AtomicLong();
    private final ProfilRateLimiter limiter = new ProfilRateLimiter(new RateLimitProperties(true,
            new RateLimitProperties.Limite(1, 1),
            Map.of("PATIENT", new RateLimitProperties.Limite(3, 1), "SERVICE", new RateLimitProperties.Limite(10, 5))),
            nanos::get);

    private boolean autorise(String cle) {
        return limiter.isAllowed("r", cle).block().isAllowed();
    }

    @Test
    void rafaleAutoriseeJusquaLaCapacitePuisRefus429() {
        assertThat(autorise("PATIENT:p1")).isTrue();
        assertThat(autorise("PATIENT:p1")).isTrue();
        assertThat(autorise("PATIENT:p1")).isTrue();
        var refus = limiter.isAllowed("r", "PATIENT:p1").block();
        assertThat(refus.isAllowed()).isFalse();
        assertThat(refus.getHeaders()).containsEntry(ProfilRateLimiter.REMAINING, "0")
                .containsEntry(ProfilRateLimiter.CAPACITY, "3").containsKey("Retry-After");
    }

    @Test
    void lesJetonsSeRechargentAvecLeTemps() {
        for (int i = 0; i < 3; i++) {
            autorise("PATIENT:p1");
        }
        assertThat(autorise("PATIENT:p1")).isFalse();
        nanos.addAndGet(1_000_000_000L); // 1 s -> 1 jeton
        assertThat(autorise("PATIENT:p1")).isTrue();
        assertThat(autorise("PATIENT:p1")).isFalse();
    }

    @Test
    void chaqueUtilisateurAsonSeau_etLesLimitesDependentDuProfil() {
        for (int i = 0; i < 3; i++) {
            autorise("PATIENT:p1");
        }
        assertThat(autorise("PATIENT:p1")).isFalse();
        assertThat(autorise("PATIENT:p2")).isTrue();          // autre patient : non pénalisé
        for (int i = 0; i < 10; i++) {
            assertThat(autorise("SERVICE:rdv")).isTrue();    // profil SERVICE : capacité 10
        }
        assertThat(autorise("ANONYME:1.2.3.4")).isTrue();    // profil par défaut : capacité 1
        assertThat(autorise("ANONYME:1.2.3.4")).isFalse();
    }

    @Test
    void lesSeauxInactifsSontPurges() {
        autorise("PATIENT:p1");
        autorise("PATIENT:p2");
        nanos.addAndGet(11L * 60 * 1_000_000_000L);
        autorise("PATIENT:p3");
        assertThat(limiter.nombreDeSeaux()).isEqualTo(1);
    }

    @Test
    void leProfilRetenuEstLeRoleLePlusLarge() {
        assertThat(ProfilKeyResolver.profil(new TestingAuthenticationToken("u", "x", "ROLE_PATIENT", "ROLE_ADMIN")))
                .isEqualTo("ADMIN");
        assertThat(ProfilKeyResolver.profil(new TestingAuthenticationToken("u", "x", "ROLE_AUTRE"))).isEqualTo("AUTHENTIFIE");
    }
}
