package tn.esprit.medibook.rendezvous;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
import java.time.*;

@FeignClient(name="medecins-service")
interface MedecinsApi {
    record Creneau(Long disponibiliteId, Long medecinId, boolean medecinActif, LocalDate date,
                   LocalTime heureDebut, LocalTime heureFin, String statut, boolean reservable) {}
    record Profil(Long id) {}

    @GetMapping("/api/medecins/moi")
    Profil moi();

    record Affectation(Long rendezVousId) {}
    record Etat(String statut, Long rendezVousId) {}

    @GetMapping("/api/disponibilites/{id}/verification")
    Creneau verifier(@PathVariable("id") Long id);

    @GetMapping("/api/disponibilites/{id}")
    Affectation consulter(@PathVariable("id") Long id);

    @PatchMapping("/api/disponibilites/{id}/statut")
    void changer(@PathVariable("id") Long id, @RequestBody Etat etat);
}
