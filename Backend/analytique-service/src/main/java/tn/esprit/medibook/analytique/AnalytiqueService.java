package tn.esprit.medibook.analytique;

import java.time.*;
import java.util.*;
import java.util.stream.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.medibook.analytique.Dto.*;

/** Calcule les indicateurs, puis en déduit des conseils par des règles simples et explicables. */
@Service
@Transactional(readOnly = true)
class AnalytiqueService {

    /** En dessous de ce nombre de rendez-vous, un pourcentage ne veut rien dire : aucun conseil n'est donné. */
    static final int MINIMUM = 5;
    static final double SEUIL_ANNULATION = 30;
    static final double SEUIL_JOUR = 35;
    static final double SEUIL_MEDECIN = 50;

    private static final String[] JOURS = {"Lundi", "Mardi", "Mercredi", "Jeudi", "Vendredi", "Samedi", "Dimanche"};

    private final EvenementRepository depot;

    AnalytiqueService(EvenementRepository depot) {
        this.depot = depot;
    }

    /** Un rendez-vous produit plusieurs événements (créé, puis annulé ou terminé) : on les regroupe. */
    private record Suivi(Long medecinId, LocalDateTime date, Set<String> types) {
        boolean annule() { return types.contains(Evenement.RDV_ANNULE); }

        boolean termine() { return types.contains(Evenement.RDV_TERMINE); }
    }

    Indicateurs indicateurs(int jours) {
        List<Evenement> evenements = depot.findBySurvenuLeGreaterThanEqual(LocalDateTime.now().minusDays(jours));
        Map<Long, Long> consultations = evenements.stream().filter(e -> e.getType().equals(Evenement.CONSULTATION))
                .collect(Collectors.groupingBy(Evenement::getMedecinId, Collectors.counting()));
        List<Suivi> suivis = evenements.stream().filter(e -> !e.getType().equals(Evenement.CONSULTATION))
                .collect(Collectors.groupingBy(Evenement::getReferenceId)).values().stream()
                .map(l -> new Suivi(l.get(0).getMedecinId(), l.get(0).getDateActe(),
                        l.stream().map(Evenement::getType).collect(Collectors.toSet())))
                .toList();

        Map<Long, List<Suivi>> parMedecin = suivis.stream().collect(Collectors.groupingBy(Suivi::medecinId));
        List<ParMedecin> medecins = Stream.concat(parMedecin.keySet().stream(), consultations.keySet().stream()).distinct()
                .map(id -> {
                    List<Suivi> l = parMedecin.getOrDefault(id, List.of());
                    long annules = l.stream().filter(Suivi::annule).count();
                    return new ParMedecin(id, l.size(), annules, l.stream().filter(Suivi::termine).count(),
                            consultations.getOrDefault(id, 0L), pourcentage(annules, l.size()));
                })
                .sorted(Comparator.comparingLong(ParMedecin::rendezVous).reversed().thenComparing(ParMedecin::medecinId))
                .toList();

        List<Suivi> maintenus = suivis.stream().filter(s -> !s.annule()).toList();
        Map<DayOfWeek, Long> semaine = maintenus.stream()
                .collect(Collectors.groupingBy(s -> s.date().getDayOfWeek(), Collectors.counting()));
        Map<Integer, Long> heures = maintenus.stream()
                .collect(Collectors.groupingBy(s -> s.date().getHour(), TreeMap::new, Collectors.counting()));

        long annules = suivis.size() - maintenus.size();
        return new Indicateurs(jours, suivis.size(), annules, suivis.stream().filter(Suivi::termine).count(),
                consultations.values().stream().mapToLong(Long::longValue).sum(), pourcentage(annules, suivis.size()), medecins,
                Arrays.stream(DayOfWeek.values())
                        .map(j -> new Repartition(JOURS[j.ordinal()], semaine.getOrDefault(j, 0L))).toList(),
                heures.entrySet().stream().map(h -> new Repartition("%02d h".formatted(h.getKey()), h.getValue())).toList());
    }

    List<Recommandation> recommandations(int jours) {
        Indicateurs i = indicateurs(jours);
        List<Recommandation> conseils = new ArrayList<>();
        for (ParMedecin m : i.medecins()) {
            if (m.rendezVous() >= MINIMUM && m.tauxAnnulation() >= SEUIL_ANNULATION) {
                conseils.add(new Recommandation(Niveau.ALERTE, "Beaucoup d'annulations",
                        "%d rendez-vous annulés ou refusés sur %d (%s %%). Vérifier le planning avec le médecin."
                                .formatted(m.annules(), m.rendezVous(), nombre(m.tauxAnnulation())), m.medecinId()));
            }
        }
        long maintenus = i.rendezVous() - i.annules();
        if (maintenus >= MINIMUM) {
            for (ParMedecin m : i.medecins()) {
                long actifs = m.rendezVous() - m.annules();
                if (i.medecins().size() > 1 && pourcentage(actifs, maintenus) >= SEUIL_MEDECIN) {
                    conseils.add(new Recommandation(Niveau.CONSEIL, "Activité concentrée sur un médecin",
                            "%d rendez-vous sur %d. Ouvrir plus de créneaux ou orienter vers un confrère."
                                    .formatted(actifs, maintenus), m.medecinId()));
                }
            }
            Repartition jour = i.jourSemaine().stream().max(Comparator.comparingLong(Repartition::nombre)).orElseThrow();
            if (pourcentage(jour.nombre(), maintenus) >= SEUIL_JOUR) {
                conseils.add(new Recommandation(Niveau.CONSEIL, "Ouvrir plus de créneaux le " + jour.libelle().toLowerCase(Locale.ROOT),
                        "%d rendez-vous sur %d sont demandés ce jour-là.".formatted(jour.nombre(), maintenus), null));
            }
        }
        if (conseils.isEmpty()) {
            conseils.add(i.rendezVous() < MINIMUM
                    ? new Recommandation(Niveau.INFO, "Pas assez de données",
                            "Il faut au moins %d rendez-vous sur la période pour donner un conseil fiable.".formatted(MINIMUM), null)
                    : new Recommandation(Niveau.INFO, "Rien à signaler", "Les indicateurs sont dans les limites habituelles.", null));
        }
        return conseils;
    }

    private static double pourcentage(long partie, long total) {
        return total == 0 ? 0 : Math.round(partie * 1000.0 / total) / 10.0;
    }

    private static String nombre(double valeur) {
        return String.format(Locale.FRANCE, "%.1f", valeur);
    }
}
