package tn.esprit.medibook.medecins.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record MedecinResponse(
        Long id,
        String utilisateurId,
        String nom,
        String prenom,
        String email,
        String telephone,
        SpecialiteResponse specialite,
        String adresseCabinet,
        String ville,
        BigDecimal tarifConsultation,
        Integer dureeConsultationMinutes,
        String biographie,
        boolean actif,
        LocalDateTime dateCreation,
        LocalDateTime dateModification) {
}
