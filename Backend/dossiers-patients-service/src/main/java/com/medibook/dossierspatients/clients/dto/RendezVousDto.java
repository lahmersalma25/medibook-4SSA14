package com.medibook.dossierspatients.clients.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Vue minimale d'un rendez-vous renvoyé par rendezvous-service (Fatma).
 * CONTRAT ATTENDU (à confirmer avec Fatma) : GET /api/rendezvous/{id}
 * -> { "id": 5001, "patientId": 101, "medecinId": 205, "statut": "CONFIRME", ... }
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class RendezVousDto {
    private Long id;
    private Long patientId;
    private Long medecinId;
    private String statut;
}
