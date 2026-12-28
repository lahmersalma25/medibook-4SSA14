package tn.esprit.medibook.medecins.security;

/** Rôles du realm Keycloak "medibook" (convertis en autorités ROLE_xxx). */
public final class Roles {
    public static final String ADMIN = "ADMIN";
    public static final String MEDECIN = "MEDECIN";
    public static final String PATIENT = "PATIENT";
    /** Compte de service (client_credentials) utilisé pour les appels inter-microservices. */
    public static final String SERVICE = "SERVICE";

    private Roles() {
    }
}
