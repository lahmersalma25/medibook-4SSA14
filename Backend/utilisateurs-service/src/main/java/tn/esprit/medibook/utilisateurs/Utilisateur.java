package tn.esprit.medibook.utilisateurs;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

/** Profil métier. Les mots de passe ne sont pas gérés ici. */
@Entity
@Table(name = "utilisateurs")
public class Utilisateur {

    /** Identifiant MediBook, partagé avec les autres services. */
    @Id
    private Long id;
    private String nom;
    private String prenom;
    private String email;
    private String telephone;
    @Enumerated(EnumType.STRING)
    private Role role;
    private boolean actif = true;
    @Column(updatable = false)
    private Instant dateCreation = Instant.now();
    @Version
    private Long version;

    protected Utilisateur() {}

    public Utilisateur(Long id, String nom, String prenom, String email, String telephone, Role role) {
        this.id = id;
        this.email = email;
        this.role = role;
        modifierProfil(nom, prenom, telephone);
    }

    public final void modifierProfil(String nom, String prenom, String telephone) {
        this.nom = nom;
        this.prenom = prenom;
        this.telephone = telephone;
    }

    public Long getId() { return id; }
    public String getNom() { return nom; }
    public String getPrenom() { return prenom; }
    public String getEmail() { return email; }
    public String getTelephone() { return telephone; }
    public Role getRole() { return role; }
    public boolean isActif() { return actif; }
    public Instant getDateCreation() { return dateCreation; }
    public void setRole(Role role) { this.role = role; }
    public void setActif(boolean actif) { this.actif = actif; }
}
