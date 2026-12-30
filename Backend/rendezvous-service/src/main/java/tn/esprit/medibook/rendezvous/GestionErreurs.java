package tn.esprit.medibook.rendezvous;

import java.util.*;
import org.springframework.core.annotation.Order;
import org.springframework.dao.*;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

/** Les autres erreurs sont déjà converties en Problem Details par Spring (spring.mvc.problemdetails). */
@Order(-1)
@RestControllerAdvice
class GestionErreurs {
    @ExceptionHandler({DataIntegrityViolationException.class, OptimisticLockingFailureException.class})
    ProblemDetail conflit() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Créneau pris ou version obsolète");
    }

    /** Une ligne par champ invalide, affichée sous le champ par l'interface. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail invalide(MethodArgumentNotValidException e) {
        Map<String,String> erreurs = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors().forEach(f -> erreurs.putIfAbsent(f.getField(), f.getDefaultMessage()));
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Données invalides");
        p.setProperty("erreurs", erreurs);
        return p;
    }
}
