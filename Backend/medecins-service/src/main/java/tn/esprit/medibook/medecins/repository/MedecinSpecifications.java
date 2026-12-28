package tn.esprit.medibook.medecins.repository;

import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;
import tn.esprit.medibook.medecins.domain.Disponibilite;
import tn.esprit.medibook.medecins.domain.Medecin;
import tn.esprit.medibook.medecins.domain.StatutDisponibilite;

import java.time.LocalDate;

/** Critères de recherche d'un praticien (cas d'utilisation "Rechercher praticien"). */
public final class MedecinSpecifications {

    private MedecinSpecifications() {
    }

    public static Specification<Medecin> actifs() {
        return (root, query, cb) -> cb.isTrue(root.get("actif"));
    }

    public static Specification<Medecin> nomContient(String texte) {
        if (texte == null || texte.isBlank()) {
            return null;
        }
        String motif = "%" + texte.trim().toLowerCase() + "%";
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("nom")), motif),
                cb.like(cb.lower(root.get("prenom")), motif));
    }

    public static Specification<Medecin> specialite(Long specialiteId) {
        if (specialiteId == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("specialite").get("id"), specialiteId);
    }

    public static Specification<Medecin> ville(String ville) {
        if (ville == null || ville.isBlank()) {
            return null;
        }
        return (root, query, cb) -> cb.equal(cb.lower(root.get("ville")), ville.trim().toLowerCase());
    }

    /** Médecins ayant au moins un créneau LIBRE à la date demandée. */
    public static Specification<Medecin> disponibleLe(LocalDate date) {
        if (date == null) {
            return null;
        }
        return (root, query, cb) -> {
            Subquery<Long> sq = query.subquery(Long.class);
            var d = sq.from(Disponibilite.class);
            sq.select(d.get("id")).where(
                    cb.equal(d.get("medecin"), root),
                    cb.equal(d.get("date"), date),
                    cb.equal(d.get("statut"), StatutDisponibilite.LIBRE));
            return cb.exists(sq);
        };
    }

    /** Charge la spécialité dans la même requête (évite le N+1) sauf pour la requête de comptage. */
    public static Specification<Medecin> avecSpecialite() {
        return (root, query, cb) -> {
            if (query.getResultType() != Long.class && query.getResultType() != long.class) {
                root.fetch("specialite", JoinType.INNER);
            }
            return null;
        };
    }
}
