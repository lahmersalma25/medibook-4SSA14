package tn.esprit.medibook.utilisateurs;

import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Toutes les erreurs sortent au format standard application/problem+json. */
@RestControllerAdvice
public class GestionErreurs extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GestionErreurs.class);

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException e,
            HttpHeaders entetes, HttpStatusCode statut, WebRequest requete) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(statut, "Requête invalide");
        p.setProperty("erreurs", e.getFieldErrors().stream().collect(Collectors.toMap(
                f -> f.getField(), f -> String.valueOf(f.getDefaultMessage()), (a, b) -> a + " ; " + b)));
        return handleExceptionInternal(e, p, entetes, statut, requete);
    }

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail accesRefuse(AccessDeniedException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "Accès refusé");
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ProblemDetail modificationConcurrente(OptimisticLockingFailureException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Modifié entre-temps, veuillez réessayer");
    }

    /** Keycloak injoignable ou en erreur : panne temporaire, rien n'a été enregistré en base. */
    @ExceptionHandler({ResourceAccessException.class, HttpServerErrorException.class})
    ProblemDetail keycloakIndisponible(RestClientException e) {
        log.warn("Keycloak indisponible : {}", e.getMessage());
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "Service d'authentification indisponible, réessayez plus tard");
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail erreurInterne(Exception e) {
        log.error("Erreur non gérée", e);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Erreur interne du serveur");
    }
}
