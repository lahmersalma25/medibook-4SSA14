package com.medibook.dossierspatients.security;

import com.medibook.dossierspatients.repositories.ConsultationRepository;
import com.medibook.dossierspatients.repositories.DossierPatientRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Règle "un patient ne lit que SON dossier".
 * L'identifiant utilisateur (géré par utilisateurs-service) est lu dans un claim du jeton Keycloak.
 * Un dossier inexistant ou appartenant à un autre patient donne le même refus (403) : aucune fuite d'information.
 */
@Component("accesDossier")
@RequiredArgsConstructor
public class AccesDossier {

    private final DossierPatientRepository dossierRepository;
    private final ConsultationRepository consultationRepository;

    @Value("${medibook.security.claim-utilisateur-id:utilisateur_id}")
    private String claimUtilisateurId;

    public boolean estLePatient(Authentication authentication, Long patientId) {
        return patientConnecte(authentication).map(id -> id.equals(patientId)).orElse(false);
    }

    public boolean peutLireDossier(Authentication authentication, Long dossierId) {
        return patientConnecte(authentication)
                .map(id -> dossierRepository.existsByIdAndPatientId(dossierId, id))
                .orElse(false);
    }

    public boolean peutLireConsultation(Authentication authentication, Long consultationId) {
        return patientConnecte(authentication)
                .map(id -> consultationRepository.existsByIdAndDossierPatientPatientId(consultationId, id))
                .orElse(false);
    }

    /** Identifiant du patient connecté, seulement si le jeton porte le rôle PATIENT. */
    private Optional<Long> patientConnecte(Authentication authentication) {
        if (authentication == null
                || authentication.getAuthorities().stream().noneMatch(a -> "ROLE_PATIENT".equals(a.getAuthority()))
                || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            return Optional.empty();
        }
        Object valeur = jwt.getClaims().get(claimUtilisateurId);
        if (valeur == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(Long.valueOf(String.valueOf(valeur)));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
}
