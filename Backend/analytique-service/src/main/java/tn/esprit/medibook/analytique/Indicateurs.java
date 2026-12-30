package tn.esprit.medibook.analytique;

import java.time.LocalDate;

/** Types renvoyés par le schéma GraphQL (graphql/schema.graphqls). */
public final class Indicateurs {

    private Indicateurs() {}

    public enum Statut { EN_ATTENTE, CONFIRME, REFUSE, ANNULE, TERMINE }

    public enum Priorite { HAUTE, MOYENNE, INFORMATION }

    public enum Sujet { CONFIRMATION, ANNULATION, COMPTE_RENDU, AFFLUENCE }

    /** Période et médecin déjà contrôlés ; medecinId vide = tous les médecins. */
    public record TableauDeBord(LocalDate du, LocalDate au, Long medecinId) {}

    public record Totaux(int rendezVous, int enAttente, int confirmes, int termines, int annules, int refuses,
                         int consultations) {
        public double tauxAnnulation() {
            return taux(annules + refuses, rendezVous);
        }
    }

    public record Jour(LocalDate jour, int maintenus, int perdus) {}

    public record ActiviteMedecin(Long medecinId, int rendezVous, int termines, int perdus) {
        public double tauxAnnulation() {
            return taux(perdus, rendezVous);
        }
    }

    public record Affluence(int jourSemaine, int heure, int demandes) {}

    public record Praticien(Long id, String nom, String specialite) {}

    public record Recommandation(Priorite priorite, Sujet sujet, String constat, String conseil, Long medecinId) {}

    public record Reprise(int rendezVous) {}

    /** Nombre par médecin, utilisé par les règles de l'aide à la décision. */
    public record Compte(Long medecinId, int nombre) {}

    private static double taux(int part, int total) {
        return total == 0 ? 0 : (double) part / total;
    }
}
