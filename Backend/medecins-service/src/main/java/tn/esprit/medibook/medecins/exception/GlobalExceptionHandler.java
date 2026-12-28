package tn.esprit.medibook.medecins.exception;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Toutes les erreurs sont renvoyées au format Problem Details (RFC 9457, application/problem+json).
 * Les erreurs standard de Spring MVC (JSON illisible, 405, 404 de route, paramètre mal typé...) sont
 * traitées par {@link ResponseEntityExceptionHandler}, qui produit lui aussi des Problem Details.
 * Règle de sécurité du cours : jamais de stack trace ni de message SQL dans la réponse.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final String TYPE_BASE = "https://medibook.tn/problemes/";

    @ExceptionHandler(RessourceIntrouvableException.class)
    ProblemDetail introuvable(RessourceIntrouvableException e, HttpServletRequest req) {
        return probleme(HttpStatus.NOT_FOUND, "ressource-introuvable", e.getMessage(), req);
    }

    @ExceptionHandler(ConflitException.class)
    ProblemDetail conflit(ConflitException e, HttpServletRequest req) {
        return probleme(HttpStatus.CONFLICT, "conflit", e.getMessage(), req);
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ProblemDetail concurrence(OptimisticLockingFailureException e, HttpServletRequest req) {
        return probleme(HttpStatus.CONFLICT, "modification-concurrente",
                "La ressource a été modifiée simultanément par une autre requête, veuillez réessayer", req);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail integrite(DataIntegrityViolationException e, HttpServletRequest req) {
        log.warn("Violation de contrainte d'intégrité : {}", e.getMostSpecificCause().getMessage());
        return probleme(HttpStatus.CONFLICT, "contrainte-integrite",
                "La requête viole une contrainte d'unicité ou d'intégrité", req);
    }

    @ExceptionHandler(RegleMetierException.class)
    ProblemDetail regle(RegleMetierException e, HttpServletRequest req) {
        return probleme(HttpStatus.BAD_REQUEST, "regle-metier", e.getMessage(), req);
    }

    @ExceptionHandler({AccesRefuseException.class, AccessDeniedException.class, AuthorizationDeniedException.class})
    ProblemDetail interdit(RuntimeException e, HttpServletRequest req) {
        String detail = e instanceof AccesRefuseException ? e.getMessage() : "Accès refusé pour votre rôle";
        return probleme(HttpStatus.FORBIDDEN, "acces-refuse", detail, req);
    }

    @ExceptionHandler(ServiceIndisponibleException.class)
    ProblemDetail indisponible(ServiceIndisponibleException e, HttpServletRequest req) {
        return probleme(HttpStatus.SERVICE_UNAVAILABLE, "service-indisponible", e.getMessage(), req);
    }

    @ExceptionHandler(PropertyReferenceException.class)
    ProblemDetail triInvalide(PropertyReferenceException e, HttpServletRequest req) {
        return probleme(HttpStatus.BAD_REQUEST, "requete-invalide", "Critère de tri inconnu : " + e.getPropertyName(), req);
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail inattendu(Exception e, HttpServletRequest req) {
        log.error("Erreur inattendue sur {} {}", req.getMethod(), req.getRequestURI(), e);
        return probleme(HttpStatus.INTERNAL_SERVER_ERROR, "erreur-interne",
                "Une erreur interne est survenue", req);
    }

    /** 400 avec le détail des champs invalides (Bean Validation). */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException e, HttpHeaders headers,
                                                                  HttpStatusCode status, WebRequest request) {
        ProblemDetail pd = e.getBody();
        pd.setType(URI.create(TYPE_BASE + "validation"));
        pd.setDetail("Un ou plusieurs champs sont invalides");
        Map<String, String> erreurs = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors().forEach(fe -> erreurs.putIfAbsent(fe.getField(), fe.getDefaultMessage()));
        e.getBindingResult().getGlobalErrors().forEach(ge -> erreurs.putIfAbsent(ge.getObjectName(), ge.getDefaultMessage()));
        pd.setProperty("erreurs", erreurs);
        return handleExceptionInternal(e, pd, headers, status, request);
    }

    private ProblemDetail probleme(HttpStatus status, String type, String detail, HttpServletRequest req) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
        pd.setType(URI.create(TYPE_BASE + type));
        pd.setTitle(status.getReasonPhrase());
        pd.setInstance(URI.create(req.getRequestURI()));
        return pd;
    }
}
