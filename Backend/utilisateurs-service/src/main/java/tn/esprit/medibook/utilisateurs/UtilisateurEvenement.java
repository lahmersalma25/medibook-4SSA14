package tn.esprit.medibook.utilisateurs;

import java.time.Instant;
import java.util.UUID;

/** Publié quand un compte ne peut plus être utilisé ; rendezvous-service annule alors ses rendez-vous. */
public record UtilisateurEvenement(UUID eventId, Long utilisateurId, UUID keycloakId, Role role,
                                   Instant occurredAt) {}
