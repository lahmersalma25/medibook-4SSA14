package com.medibook.dossierspatients.services;

import com.medibook.dossierspatients.clients.MedecinClient;
import com.medibook.dossierspatients.clients.RendezVousClient;
import com.medibook.dossierspatients.clients.UtilisateurClient;
import com.medibook.dossierspatients.clients.dto.MedecinDto;
import com.medibook.dossierspatients.clients.dto.RendezVousDto;
import com.medibook.dossierspatients.clients.dto.UtilisateurDto;
import com.medibook.dossierspatients.exceptions.ConflitMetierException;
import com.medibook.dossierspatients.exceptions.DonneesIncoherentesException;
import com.medibook.dossierspatients.exceptions.ResourceNotFoundException;
import com.medibook.dossierspatients.exceptions.ServiceDistantException;
import feign.FeignException;
import feign.RetryableException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.net.SocketTimeoutException;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Vérifications synchrones (OpenFeign) auprès des microservices des collègues.
 * Aucune donnée distante n'est inventée : en cas d'échec, une erreur claire est renvoyée.
 */
@Service
public class VerificationDistanteService {

    private static final String ROLE_PATIENT = "PATIENT";

    private final UtilisateurClient utilisateurClient;
    private final MedecinClient medecinClient;
    private final RendezVousClient rendezVousClient;
    private final List<String> statutsAutorises;

    public VerificationDistanteService(
            UtilisateurClient utilisateurClient,
            MedecinClient medecinClient,
            RendezVousClient rendezVousClient,
            @Value("${medibook.consultation.statuts-rendez-vous-autorises:CONFIRME,TERMINE}")
            List<String> statutsAutorises
    ) {
        this.utilisateurClient = utilisateurClient;
        this.medecinClient = medecinClient;
        this.rendezVousClient = rendezVousClient;
        this.statutsAutorises = statutsAutorises.stream().map(s -> s.trim().toUpperCase()).toList();
    }

    /** Le patient doit exister dans utilisateurs-service et, si le rôle est fourni, être un PATIENT. */
    public void verifierPatient(Long patientId) {
        UtilisateurDto utilisateur = appeler("utilisateurs-service",
                "Patient introuvable dans utilisateurs-service (id " + patientId + ").",
                () -> utilisateurClient.getUtilisateurById(patientId));

        if (utilisateur.getRole() != null && !ROLE_PATIENT.equalsIgnoreCase(utilisateur.getRole())) {
            throw new DonneesIncoherentesException(
                    "L'utilisateur " + patientId + " n'a pas le profil PATIENT (rôle : " + utilisateur.getRole() + ").");
        }
    }

    /** Le médecin doit exister dans medecins-service. */
    public MedecinDto verifierMedecin(Long medecinId) {
        return appeler("medecins-service",
                "Médecin introuvable dans medecins-service (id " + medecinId + ").",
                () -> medecinClient.getMedecinById(medecinId));
    }

    /**
     * Le rendez-vous doit exister, appartenir au patient du dossier, concerner le même médecin
     * et avoir un statut autorisant la consultation.
     */
    public void verifierRendezVous(Long rendezVousId, Long patientId, Long medecinId) {
        RendezVousDto rdv = appeler("rendezvous-service",
                "Rendez-vous introuvable dans rendezvous-service (id " + rendezVousId + ").",
                () -> rendezVousClient.getRendezVousById(rendezVousId));

        if (!Objects.equals(rdv.getPatientId(), patientId)) {
            throw new DonneesIncoherentesException(
                    "Le rendez-vous " + rendezVousId + " n'appartient pas au patient " + patientId + ".");
        }
        if (!Objects.equals(rdv.getMedecinId(), medecinId)) {
            throw new DonneesIncoherentesException(
                    "Le médecin " + medecinId + " ne correspond pas au médecin du rendez-vous " + rendezVousId + ".");
        }
        String statut = rdv.getStatut() == null ? "" : rdv.getStatut().toUpperCase();
        if (!statutsAutorises.contains(statut)) {
            throw new ConflitMetierException(
                    "Le statut du rendez-vous " + rendezVousId + " (" + rdv.getStatut()
                            + ") ne permet pas d'enregistrer une consultation. Statuts autorisés : " + statutsAutorises);
        }
    }

    /** Traduit les erreurs Feign en erreurs HTTP claires (404, 503, 504). */
    private <T> T appeler(String service, String messageIntrouvable, Supplier<T> appel) {
        try {
            T resultat = appel.get();
            if (resultat == null) {
                throw new ResourceNotFoundException(messageIntrouvable);
            }
            return resultat;
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException(messageIntrouvable);
        } catch (RetryableException ex) {
            if (estTimeout(ex)) {
                throw new ServiceDistantException(HttpStatus.GATEWAY_TIMEOUT,
                        "Délai de réponse dépassé pour " + service + ".", ex);
            }
            throw new ServiceDistantException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Le microservice " + service + " est injoignable.", ex);
        } catch (FeignException ex) {
            // 503 du LoadBalancer (aucune instance dans Eureka), 5xx distant, ou réponse inattendue
            throw new ServiceDistantException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Le microservice " + service + " est indisponible (statut " + ex.status() + ").", ex);
        }
    }

    private boolean estTimeout(Throwable ex) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof SocketTimeoutException) {
                return true;
            }
        }
        return false;
    }
}
