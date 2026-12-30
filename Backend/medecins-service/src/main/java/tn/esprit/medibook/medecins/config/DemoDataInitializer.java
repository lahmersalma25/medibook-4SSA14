package tn.esprit.medibook.medecins.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.medibook.medecins.domain.Disponibilite;
import tn.esprit.medibook.medecins.domain.Medecin;
import tn.esprit.medibook.medecins.repository.DisponibiliteRepository;
import tn.esprit.medibook.medecins.repository.MedecinRepository;
import tn.esprit.medibook.medecins.repository.SpecialiteRepository;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Jeu de démonstration (médecins + créneaux des 7 prochains jours ouvrés).
 * Les utilisateurId correspondent aux comptes du realm Keycloak importé (Documentation/Keycloak/medibook-realm.json).
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "medibook.demo", name = "enabled", havingValue = "true")
public class DemoDataInitializer implements ApplicationRunner {

    public static final String UTILISATEUR_DR_BENSALAH = "b7d8a0c2-1f4e-4c39-9a51-0d2b6f3e8a11";
    public static final String UTILISATEUR_DR_TRABELSI = "c3e9b1d4-2a5f-4d4a-8b62-1e3c7a4f9b22";

    private final MedecinRepository medecinRepository;
    private final SpecialiteRepository specialiteRepository;
    private final DisponibiliteRepository disponibiliteRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (medecinRepository.count() > 0) {
            return;
        }
        var specialites = specialiteRepository.findAll();
        if (specialites.size() < 4) {
            return;
        }
        List<Medecin> medecins = medecinRepository.saveAll(List.of(
                medecin(UTILISATEUR_DR_BENSALAH, "Ben Salah", "Amira", "amira.bensalah@medibook.tn", specialites.get(1), "Tunis", 30),
                medecin(UTILISATEUR_DR_TRABELSI, "Trabelsi", "Karim", "karim.trabelsi@medibook.tn", specialites.get(0), "Ariana", 20),
                medecin(null, "Haddad", "Sonia", "sonia.haddad@medibook.tn", specialites.get(3), "Sousse", 30)));

        LocalDate jour = LocalDate.now().plusDays(1);
        int joursCrees = 0;
        while (joursCrees < 7) {
            if (jour.getDayOfWeek() != DayOfWeek.SATURDAY && jour.getDayOfWeek() != DayOfWeek.SUNDAY) {
                for (Medecin m : medecins) {
                    LocalTime debut = LocalTime.of(9, 0);
                    while (!debut.plusMinutes(m.getDureeConsultationMinutes()).isAfter(LocalTime.of(12, 0))) {
                        LocalTime fin = debut.plusMinutes(m.getDureeConsultationMinutes());
                        disponibiliteRepository.save(Disponibilite.builder()
                                .medecin(m).date(jour).heureDebut(debut).heureFin(fin).build());
                        debut = fin;
                    }
                }
                joursCrees++;
            }
            jour = jour.plusDays(1);
        }
        log.info("Données de démonstration créées : {} médecins et leurs créneaux", medecins.size());
    }

    private Medecin medecin(String utilisateurId, String nom, String prenom, String email,
                            tn.esprit.medibook.medecins.domain.Specialite specialite, String ville, int duree) {
        return Medecin.builder().utilisateurId(utilisateurId).nom(nom).prenom(prenom).email(email)
                .telephone("+216 71 000 000").specialite(specialite).ville(ville)
                .adresseCabinet("Centre médical " + ville).tarifConsultation(new BigDecimal("60.00"))
                .dureeConsultationMinutes(duree).actif(true).build();
    }
}
