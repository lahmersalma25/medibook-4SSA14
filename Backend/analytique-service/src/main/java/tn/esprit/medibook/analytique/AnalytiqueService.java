package tn.esprit.medibook.analytique;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import tn.esprit.medibook.analytique.Indicateurs.*;
import tn.esprit.medibook.analytique.ServicesDistants.MedecinsClient;
import tn.esprit.medibook.analytique.ServicesDistants.RendezVousClient;

@Service
class AnalytiqueService {

    static final int PERIODE_MAX = 366;
    private static final Logger log = LoggerFactory.getLogger(AnalytiqueService.class);

    static class ServiceIndisponible extends RuntimeException {
        ServiceIndisponible(String service, Throwable cause) {
            super(service + " est indisponible, réessayez dans quelques instants", cause);
        }
    }

    private final IndicateursRepository depot;
    private final MedecinsClient medecins;
    private final RendezVousClient rendezVous;
    private final CircuitBreakerRegistry circuits;
    /** Derniers praticiens lus : les noms restent affichés pendant une panne de medecins-service. */
    private final Map<Long, Praticien> connus = new ConcurrentHashMap<>();

    AnalytiqueService(IndicateursRepository depot, MedecinsClient medecins, RendezVousClient rendezVous,
                      CircuitBreakerRegistry circuits) {
        this.depot = depot;
        this.medecins = medecins;
        this.rendezVous = rendezVous;
        this.circuits = circuits;
    }

    /** Un médecin est toujours ramené à ses propres chiffres, quel que soit le medecinId demandé. */
    TableauDeBord ouvrir(LocalDate du, LocalDate au, Long medecinId, boolean admin) {
        LocalDate debut = du != null ? du : (au != null ? au : LocalDate.now()).minusDays(30);
        LocalDate fin = au != null ? au : (du != null ? du.plusDays(60) : LocalDate.now().plusDays(30));
        if (fin.isBefore(debut) || ChronoUnit.DAYS.between(debut, fin) > PERIODE_MAX) {
            throw new IllegalArgumentException("Période invalide : la fin suit le début, sur " + PERIODE_MAX + " jours au plus");
        }
        if (admin) {
            return new TableauDeBord(debut, fin, medecinId);
        }
        Long moi = appeler("medecins-service", () -> medecins.moi().id());
        if (medecinId != null && !medecinId.equals(moi)) {
            throw new AccessDeniedException("Un médecin ne consulte que ses propres indicateurs");
        }
        return new TableauDeBord(debut, fin, moi);
    }

    /** Une ligne par jour de la période, même sans rendez-vous, pour que la courbe ne saute pas de jour. */
    List<Jour> parJour(TableauDeBord t) {
        Map<LocalDate, Jour> connus = depot.parJour(t).stream().collect(Collectors.toMap(Jour::jour, Function.identity()));
        List<Jour> jours = new ArrayList<>();
        for (LocalDate j = t.du(); !j.isAfter(t.au()); j = j.plusDays(1)) {
            jours.add(connus.getOrDefault(j, new Jour(j, 0, 0)));
        }
        return jours;
    }

    /** Un seul appel à medecins-service pour toute la liste ; en cas de panne, le tableau de bord reste lisible. */
    Map<Long, Praticien> praticiens(Collection<Long> ids, boolean admin) {
        try {
            appeler("medecins-service", () -> medecins.rechercher(100, admin)).content().forEach(m -> connus.put(m.id(),
                    new Praticien(m.id(), "Dr " + m.prenom() + " " + m.nom(), m.specialite() == null ? null : m.specialite().libelle())));
        } catch (ServiceIndisponible e) {
            log.warn("Noms des praticiens non rafraîchis : {}", e.getMessage());
        }
        return ids.stream().distinct().collect(Collectors.toMap(Function.identity(),
                id -> connus.getOrDefault(id, new Praticien(id, "Médecin n° " + id, null))));
    }

    Reprise reprendreHistorique() {
        LocalDateTime debut = LocalDateTime.now();
        int lus = 0;
        int pages = 1;
        for (int p = 0; p < pages; p++) {
            int page = p;
            var reponse = appeler("rendezvous-service", () -> rendezVous.lister(page, 100));
            pages = reponse.page().totalPages();
            for (var r : reponse.content()) {
                depot.projeterRendezVous(r.id(), r.medecinId(), r.date().atTime(r.heureDebut()), r.statut(), debut);
                lus++;
            }
        }
        return new Reprise(lus);
    }

    private <T> T appeler(String service, Supplier<T> appel) {
        try {
            return circuits.circuitBreaker(service).executeSupplier(appel);
        } catch (FeignException.Forbidden | FeignException.NotFound e) {
            throw new AccessDeniedException("Aucun profil médecin pour ce compte");
        } catch (FeignException | CallNotPermittedException e) {
            throw new ServiceIndisponible(service, e);
        }
    }
}
