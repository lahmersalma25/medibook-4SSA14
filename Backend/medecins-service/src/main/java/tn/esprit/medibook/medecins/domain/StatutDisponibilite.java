package tn.esprit.medibook.medecins.domain;

/**
 * Cycle de vie d'un créneau.
 * <pre>
 * LIBRE    --(réservation par Rendez-vous)-->  RESERVEE
 * RESERVEE --(annulation du rendez-vous)---->  LIBRE
 * LIBRE    --(médecin indisponible)--------->  BLOQUEE
 * BLOQUEE  --(médecin de nouveau disponible)>  LIBRE
 * RESERVEE --(médecin indisponible)--------->  BLOQUEE  (+ événement disponibilite.annulee)
 * </pre>
 */
public enum StatutDisponibilite {
    LIBRE,
    RESERVEE,
    BLOQUEE
}
