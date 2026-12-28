package tn.esprit.medibook.medecins.mapper;

import tn.esprit.medibook.medecins.domain.Disponibilite;
import tn.esprit.medibook.medecins.domain.Medecin;
import tn.esprit.medibook.medecins.domain.Specialite;
import tn.esprit.medibook.medecins.domain.StatutDisponibilite;
import tn.esprit.medibook.medecins.dto.*;

import java.time.LocalDate;

/** Conversion entités <-> représentations : l'API expose un contrat, pas le modèle JPA. */
public final class MedecinMapper {

    private MedecinMapper() {
    }

    public static SpecialiteResponse toResponse(Specialite s) {
        return new SpecialiteResponse(s.getId(), s.getLibelle(), s.getDescription());
    }

    public static MedecinResponse toResponse(Medecin m) {
        return new MedecinResponse(m.getId(), m.getUtilisateurId(), m.getNom(), m.getPrenom(), m.getEmail(),
                m.getTelephone(), toResponse(m.getSpecialite()), m.getAdresseCabinet(), m.getVille(),
                m.getTarifConsultation(), m.getDureeConsultationMinutes(), m.getBiographie(), m.isActif(),
                m.getDateCreation(), m.getDateModification());
    }

    public static void copier(MedecinRequest r, Specialite specialite, Medecin m) {
        m.setUtilisateurId(blankToNull(r.utilisateurId()));
        m.setNom(r.nom().trim());
        m.setPrenom(r.prenom().trim());
        m.setEmail(r.email().trim().toLowerCase());
        m.setTelephone(r.telephone());
        m.setSpecialite(specialite);
        m.setAdresseCabinet(r.adresseCabinet());
        m.setVille(r.ville().trim());
        m.setTarifConsultation(r.tarifConsultation());
        m.setDureeConsultationMinutes(r.dureeConsultationMinutes());
        m.setBiographie(r.biographie());
    }

    public static DisponibiliteResponse toResponse(Disponibilite d) {
        return new DisponibiliteResponse(d.getId(), d.getMedecin().getId(), d.getDate(), d.getHeureDebut(),
                d.getHeureFin(), d.getStatut(), d.getRendezVousId(), d.getMotif());
    }

    public static VerificationDisponibiliteResponse toVerification(Disponibilite d) {
        boolean reservable = d.getStatut() == StatutDisponibilite.LIBRE
                && d.getMedecin().isActif()
                && !d.getDate().isBefore(LocalDate.now());
        return new VerificationDisponibiliteResponse(d.getId(), d.getMedecin().getId(), d.getMedecin().isActif(),
                d.getDate(), d.getHeureDebut(), d.getHeureFin(), d.getStatut(), reservable);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
