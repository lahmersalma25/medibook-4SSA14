package tn.esprit.medibook.medecins.client;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tn.esprit.medibook.medecins.exception.ServiceIndisponibleException;

import java.util.Optional;

/**
 * Appel synchrone résilient au microservice Utilisateurs.
 * <ul>
 *   <li>Timeout : connect 2 s / read 3 s (configuration OpenFeign) ;</li>
 *   <li>Retry : 3 tentatives avec back-off exponentiel, uniquement sur les erreurs transitoires (5xx, réseau) ;</li>
 *   <li>Circuit breaker : s'ouvre au-delà de 50 % d'échecs, évite l'effet cascade ;</li>
 *   <li>Repli : 503 Service Unavailable explicite (on ne crée pas un profil lié à un compte non vérifié).</li>
 * </ul>
 * Un 404 distant n'est pas une panne : il signifie "compte inexistant" et est renvoyé comme Optional vide.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UtilisateurVerificationService {

    public static final String RESILIENCE_ID = "utilisateurs";

    private final UtilisateurClient utilisateurClient;

    @Retry(name = RESILIENCE_ID, fallbackMethod = "repli")
    @CircuitBreaker(name = RESILIENCE_ID)
    public Optional<UtilisateurDto> rechercher(String utilisateurId) {
        try {
            return Optional.ofNullable(utilisateurClient.obtenirUtilisateur(utilisateurId));
        } catch (FeignException.NotFound e) {
            return Optional.empty();
        }
    }

    @SuppressWarnings("unused")
    private Optional<UtilisateurDto> repli(String utilisateurId, Throwable cause) {
        log.warn("Microservice Utilisateurs indisponible pour le compte {} : {}", utilisateurId, cause.toString());
        throw new ServiceIndisponibleException(
                "Le service Utilisateurs est momentanément indisponible : vérification du compte impossible, "
                        + "réessayez plus tard", cause);
    }
}
