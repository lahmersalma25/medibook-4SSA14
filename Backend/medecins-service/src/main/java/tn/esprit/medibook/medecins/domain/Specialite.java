package tn.esprit.medibook.medecins.domain;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "specialite")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Specialite {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String libelle;

    @Column(length = 500)
    private String description;
}
