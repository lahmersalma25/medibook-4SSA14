package tn.esprit.medibook.rendezvous;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

@FeignClient(name="utilisateurs-service")
interface UtilisateursApi {
    record Compte(Long id, String nom, String prenom, String role, boolean actif) {}

    @GetMapping("/api/utilisateurs/{id}")
    Compte lire(@PathVariable("id") Long id);
}
