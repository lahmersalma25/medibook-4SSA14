package tn.esprit.medibook.analytique;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Service;
import tn.esprit.medibook.analytique.Indicateurs.*;

/** Règles d'aide à la décision : des indicateurs aux actions à mener, de la plus urgente à la moins urgente. */
@Service
class AideDecision {

    /** Seuils réglables dans le Config Server sans recompiler. */
    @ConfigurationProperties("medibook.analytique")
    record Seuils(double tauxAnnulation, int minimumRendezVous, double partAffluence) {}

    private final IndicateursRepository depot;
    private final Seuils seuils;

    AideDecision(IndicateursRepository depot, Seuils seuils) {
        this.depot = depot;
        this.seuils = seuils;
    }

    List<Recommandation> recommander(TableauDeBord t) {
        List<Recommandation> r = new ArrayList<>();
        LocalDate aujourdhui = LocalDate.now();
        for (Compte c : depot.enAttente(new TableauDeBord(aujourdhui, aujourdhui.plusDays(2), t.medecinId()))) {
            r.add(new Recommandation(Priorite.HAUTE, Sujet.CONFIRMATION,
                    pluriel(c.nombre(), "demande attend", "demandes attendent") + " une réponse pour les deux prochains jours",
                    "Confirmer ou refuser ces demandes pour que les patients soient fixés", c.medecinId()));
        }
        for (ActiviteMedecin m : depot.parMedecin(t, 100)) {
            if (m.rendezVous() >= seuils.minimumRendezVous() && m.tauxAnnulation() >= seuils.tauxAnnulation()) {
                r.add(new Recommandation(Priorite.HAUTE, Sujet.ANNULATION,
                        m.perdus() + " rendez-vous sur " + m.rendezVous() + " annulés ou refusés",
                        "Revoir les horaires proposés et rappeler les patients la veille", m.medecinId()));
            }
        }
        for (Compte c : depot.comptesRendusManquants(t)) {
            r.add(new Recommandation(Priorite.MOYENNE, Sujet.COMPTE_RENDU,
                    pluriel(c.nombre(), "rendez-vous terminé", "rendez-vous terminés") + " sans consultation enregistrée",
                    "Compléter les dossiers patients", c.medecinId()));
        }
        List<Affluence> affluence = depot.affluence(t);
        int total = affluence.stream().mapToInt(Affluence::demandes).sum();
        affluence.stream().max(Comparator.comparingInt(Affluence::demandes))
                .filter(a -> total >= seuils.minimumRendezVous() && a.demandes() >= seuils.partAffluence() * total)
                .ifPresent(a -> r.add(new Recommandation(Priorite.INFORMATION, Sujet.AFFLUENCE,
                        "Le " + DayOfWeek.of(a.jourSemaine()).getDisplayName(TextStyle.FULL, Locale.FRENCH) + " à " + a.heure()
                                + " h concentre " + Math.round(100.0 * a.demandes() / total) + " % des demandes",
                        "Ouvrir des créneaux supplémentaires sur cette tranche horaire", null)));
        return r;
    }

    private static String pluriel(int nombre, String un, String plusieurs) {
        return nombre + " " + (nombre == 1 ? un : plusieurs);
    }
}
