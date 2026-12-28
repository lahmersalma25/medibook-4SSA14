package tn.esprit.medibook.medecins.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Client OpenFeign vers le microservice Utilisateurs (Gestion des Utilisateurs).
 * Le nom logique "utilisateurs-service" est résolu dynamiquement par Eureka + Spring Cloud LoadBalancer :
 * aucune adresse IP n'est écrite dans le code.
 */
@FeignClient(name = "utilisateurs-service", path = "/api/utilisateurs")
public interface UtilisateurClient {

    @GetMapping("/{id}")
    UtilisateurDto obtenirUtilisateur(@PathVariable("id") String id);
}
