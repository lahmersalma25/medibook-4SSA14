package tn.esprit.medibook.analytique;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

class Dto {
    record Indicateurs(
            @Schema(description = "Période étudiée, en jours", example = "30") int jours,
            @Schema(description = "Rendez-vous suivis pendant la période", example = "24") long rendezVous,
            @Schema(description = "Annulés par le patient ou refusés par le médecin", example = "3") long annules,
            @Schema(example = "8") long termines,
            @Schema(example = "15") long consultations,
            @Schema(description = "En pourcentage des rendez-vous", example = "12.5") double tauxAnnulation,
            @Schema(description = "Un élément par médecin, le plus demandé en premier") List<ParMedecin> medecins,
            @Schema(description = "Rendez-vous non annulés, du lundi au dimanche") List<Repartition> jourSemaine,
            @Schema(description = "Rendez-vous non annulés, par heure de début") List<Repartition> heures) {}

    record ParMedecin(@Schema(example = "1") Long medecinId, @Schema(example = "12") long rendezVous,
                      @Schema(example = "2") long annules, @Schema(example = "4") long termines,
                      @Schema(example = "6") long consultations,
                      @Schema(example = "16.7") double tauxAnnulation) {}

    record Repartition(@Schema(example = "Lundi") String libelle, @Schema(example = "7") long nombre) {}

    enum Niveau { ALERTE, CONSEIL, INFO }

    record Recommandation(@Schema(example = "CONSEIL") Niveau niveau,
                          @Schema(example = "Ouvrir plus de créneaux le lundi") String titre,
                          @Schema(description = "Chiffres qui expliquent le conseil") String explication,
                          @Schema(description = "Médecin concerné, ou null", example = "1") Long medecinId) {}
}
