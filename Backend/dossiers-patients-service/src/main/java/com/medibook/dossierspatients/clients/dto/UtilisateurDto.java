package com.medibook.dossierspatients.clients.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Vue minimale d'un utilisateur renvoyé par utilisateurs-service (Khalil).
 * Seuls les champs nécessaires sont lus ; les autres champs sont ignorés.
 * CONTRAT ATTENDU (à confirmer avec Khalil) : GET /api/utilisateurs/{id} -> { "id": 101, "role": "PATIENT", ... }
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class UtilisateurDto {
    private Long id;
    /** PATIENT, MEDECIN ou ADMIN. Peut être absent selon le contrat réel. */
    private String role;
}
