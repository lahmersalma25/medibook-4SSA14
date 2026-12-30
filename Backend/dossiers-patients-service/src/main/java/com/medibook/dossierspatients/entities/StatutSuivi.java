package com.medibook.dossierspatients.entities;

/** État du suivi médical d'un rendez-vous terminé. */
public enum StatutSuivi {
    /** Rendez-vous terminé, consultation pas encore enregistrée dans le dossier. */
    A_DOCUMENTER,
    /** Une consultation liée à ce rendez-vous existe dans le dossier. */
    DOCUMENTE,
    /** Rendez-vous terminé pour un patient qui n'a pas encore de dossier médical. */
    DOSSIER_ABSENT
}
