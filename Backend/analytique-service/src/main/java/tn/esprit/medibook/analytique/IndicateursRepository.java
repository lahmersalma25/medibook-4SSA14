package tn.esprit.medibook.analytique;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.medibook.analytique.Indicateurs.*;

/** Projections et agrégats SQL : c'est PostgreSQL qui compte, pas le service. */
@Repository
class IndicateursRepository {

    private static final String PERIMETRE = """
             WHERE jour BETWEEN :du AND :au AND (CAST(:medecinId AS BIGINT) IS NULL OR medecin_id = :medecinId)
            """;
    private static final String PERDUS = "count(*) FILTER (WHERE statut IN ('ANNULE', 'REFUSE'))";

    private final JdbcClient jdbc;

    IndicateursRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Idempotent, et insensible à l'ordre d'arrivée : un événement plus ancien que la projection est ignoré. */
    @Transactional
    void projeterRendezVous(Long id, Long medecinId, LocalDateTime debut, Statut statut, LocalDateTime majLe) {
        int modifies = rendezVous("""
                UPDATE rendez_vous SET medecin_id = :medecinId, jour = :jour, jour_semaine = :jourSemaine, heure = :heure,
                       statut = :statut, maj_le = :majLe
                 WHERE id = :id AND maj_le <= :majLe""", id, medecinId, debut, statut, majLe);
        if (modifies == 0) {
            rendezVous("""
                    INSERT INTO rendez_vous (id, medecin_id, jour, jour_semaine, heure, statut, maj_le)
                    VALUES (:id, :medecinId, :jour, :jourSemaine, :heure, :statut, :majLe) ON CONFLICT DO NOTHING""",
                    id, medecinId, debut, statut, majLe);
        }
    }

    private int rendezVous(String sql, Long id, Long medecinId, LocalDateTime debut, Statut statut, LocalDateTime majLe) {
        return jdbc.sql(sql).param("id", id).param("medecinId", medecinId).param("jour", debut.toLocalDate())
                .param("jourSemaine", debut.getDayOfWeek().getValue()).param("heure", debut.getHour())
                .param("statut", statut.name()).param("majLe", majLe).update();
    }

    void projeterConsultation(Long id, Long medecinId, LocalDate jour, boolean avecRendezVous) {
        jdbc.sql("""
                INSERT INTO consultation (id, medecin_id, jour, avec_rendez_vous)
                VALUES (:id, :medecinId, :jour, :avecRendezVous) ON CONFLICT DO NOTHING""")
                .param("id", id).param("medecinId", medecinId).param("jour", jour)
                .param("avecRendezVous", avecRendezVous).update();
    }

    Totaux totaux(TableauDeBord t) {
        return dans(t, """
                SELECT count(*) AS rendez_vous,
                       count(*) FILTER (WHERE statut = 'EN_ATTENTE') AS en_attente,
                       count(*) FILTER (WHERE statut = 'CONFIRME') AS confirmes,
                       count(*) FILTER (WHERE statut = 'TERMINE') AS termines,
                       count(*) FILTER (WHERE statut = 'ANNULE') AS annules,
                       count(*) FILTER (WHERE statut = 'REFUSE') AS refuses,
                       (SELECT count(*) FROM consultation""" + PERIMETRE + ") AS consultations FROM rendez_vous" + PERIMETRE)
                .query(Totaux.class).single();
    }

    List<Jour> parJour(TableauDeBord t) {
        return dans(t, "SELECT jour, count(*) - " + PERDUS + " AS maintenus, " + PERDUS + " AS perdus FROM rendez_vous"
                + PERIMETRE + "GROUP BY jour ORDER BY jour").query(Jour.class).list();
    }

    List<ActiviteMedecin> parMedecin(TableauDeBord t, int limite) {
        return dans(t, "SELECT medecin_id, count(*) AS rendez_vous, count(*) FILTER (WHERE statut = 'TERMINE') AS termines, "
                + PERDUS + " AS perdus FROM rendez_vous" + PERIMETRE
                + "GROUP BY medecin_id ORDER BY rendez_vous DESC, medecin_id LIMIT :limite")
                .param("limite", limite).query(ActiviteMedecin.class).list();
    }

    List<Affluence> affluence(TableauDeBord t) {
        return dans(t, "SELECT jour_semaine, heure, count(*) AS demandes FROM rendez_vous" + PERIMETRE
                + "GROUP BY jour_semaine, heure ORDER BY jour_semaine, heure").query(Affluence.class).list();
    }

    List<Compte> enAttente(TableauDeBord t) {
        return dans(t, "SELECT medecin_id, count(*) AS nombre FROM rendez_vous" + PERIMETRE
                + "AND statut = 'EN_ATTENTE' GROUP BY medecin_id ORDER BY nombre DESC, medecin_id").query(Compte.class).list();
    }

    /** Rendez-vous terminés moins consultations liées à un rendez-vous, médecin par médecin. */
    List<Compte> comptesRendusManquants(TableauDeBord t) {
        return dans(t, "SELECT r.medecin_id, r.n - COALESCE(c.n, 0) AS nombre FROM (SELECT medecin_id, count(*) AS n FROM rendez_vous"
                + PERIMETRE + "AND statut = 'TERMINE' GROUP BY medecin_id) r LEFT JOIN (SELECT medecin_id, count(*) AS n FROM consultation"
                + PERIMETRE + "AND avec_rendez_vous GROUP BY medecin_id) c ON c.medecin_id = r.medecin_id"
                + " WHERE r.n > COALESCE(c.n, 0) ORDER BY nombre DESC, r.medecin_id").query(Compte.class).list();
    }

    private JdbcClient.StatementSpec dans(TableauDeBord t, String sql) {
        return jdbc.sql(sql).param("du", t.du()).param("au", t.au()).param("medecinId", t.medecinId());
    }
}
