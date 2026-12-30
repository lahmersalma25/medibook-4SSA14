package com.medibook.dossierspatients.clients.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Vue minimale d'un médecin renvoyé par medecins-service (Salma).
 * Contrat vérifié sur le code réel : GET /api/medecins/{id}
 * -> { "id": 1, "nom": "...", "prenom": "...", "specialite": { "id": 2, "libelle": "..." }, "actif": true, ... }
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class MedecinDto {

    private Long id;
    private String nom;
    private String prenom;
    private Specialite specialite;

    /** medecins-service renvoie la spécialité sous forme d'objet, pas de texte. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Specialite(Long id, String libelle) {
    }
}
