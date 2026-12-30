package tn.esprit.medibook.analytique;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Appels synchrones par nom de service (Eureka) ; le jeton de l'utilisateur est relayé par {@link SecurityConfig}. */
final class ServicesDistants {

    private ServicesDistants() {}

    @FeignClient(name = "medecins-service")
    interface MedecinsClient {

        record Specialite(String libelle) {}

        record Medecin(Long id, String nom, String prenom, Specialite specialite) {}

        record PageMedecins(List<Medecin> content) {}

        @GetMapping("/api/medecins")
        PageMedecins rechercher(@RequestParam("size") int taille, @RequestParam("inclureInactifs") boolean inclureInactifs);

        @GetMapping("/api/medecins/moi")
        Medecin moi();
    }

    @FeignClient(name = "rendezvous-service")
    interface RendezVousClient {

        record RendezVous(Long id, Long medecinId, LocalDate date, LocalTime heureDebut, Indicateurs.Statut statut) {}

        record Pagination(int totalPages) {}

        record PageRendezVous(List<RendezVous> content, Pagination page) {}

        @GetMapping("/api/rendezvous")
        PageRendezVous lister(@RequestParam("page") int page, @RequestParam("taille") int taille);
    }
}
