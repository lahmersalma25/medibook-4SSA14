package tn.esprit.medibook.medecins.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import tn.esprit.medibook.medecins.config.MedibookProperties;
import tn.esprit.medibook.medecins.domain.Disponibilite;
import tn.esprit.medibook.medecins.domain.Medecin;
import tn.esprit.medibook.medecins.domain.StatutDisponibilite;
import tn.esprit.medibook.medecins.dto.ChangementStatutRequest;
import tn.esprit.medibook.medecins.dto.CreneauxLotRequest;
import tn.esprit.medibook.medecins.exception.ConflitException;
import tn.esprit.medibook.medecins.exception.RegleMetierException;
import tn.esprit.medibook.medecins.messaging.DisponibiliteEvenement;
import tn.esprit.medibook.medecins.messaging.EvenementSortant;
import tn.esprit.medibook.medecins.messaging.RendezVousEvenement;
import tn.esprit.medibook.medecins.repository.DisponibiliteRepository;
import tn.esprit.medibook.medecins.security.UtilisateurCourant;

import java.time.*;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

/** Tests unitaires (JUnit 5 + Mockito) des règles métier, avec une horloge figée. */
@ExtendWith(MockitoExtension.class)
class DisponibiliteServiceTest {

    // lundi 11 janvier 2027, 08:00
    private final Clock clock = Clock.fixed(LocalDateTime.of(2027, 1, 11, 8, 0).atZone(ZoneId.systemDefault()).toInstant(),
            ZoneId.systemDefault());

    @Mock
    DisponibiliteRepository repository;
    @Mock
    MedecinService medecinService;
    @Mock
    UtilisateurCourant utilisateurCourant;
    @Mock
    ApplicationEventPublisher evenements;

    DisponibiliteService service;
    Medecin medecin;

    private static MedibookProperties proprietes() {
        MedibookProperties p = new MedibookProperties();
        p.getDisponibilites().setCreneauxMaxParLot(50);
        return p;
    }

    @BeforeEach
    void init() {
        service = new DisponibiliteService(repository, medecinService, utilisateurCourant, evenements,
                proprietes(), clock);
        medecin = Medecin.builder().id(1L).actif(true).dureeConsultationMinutes(20).build();
    }

    @Test
    void lot_decoupeLaPlage_respecteLesJoursEtIgnoreLesChevauchements() {
        when(medecinService.charger(1L)).thenReturn(medecin);
        LocalDate lundi = LocalDate.of(2027, 1, 11);
        Disponibilite existant = Disponibilite.builder().id(9L).medecin(medecin).date(lundi)
                .heureDebut(LocalTime.of(9, 0)).heureFin(LocalTime.of(9, 20)).build();
        when(repository.findByMedecinIdAndDate(eq(1L), any())).thenAnswer(inv ->
                inv.getArgument(1).equals(lundi) ? List.of(existant) : List.of());
        when(repository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

        // du lundi au dimanche, seulement lundi et mercredi, 09:00-10:00 par créneaux de 20 min (durée du médecin)
        var crees = service.creerLot(1L, new CreneauxLotRequest(lundi, lundi.plusDays(6), LocalTime.of(9, 0),
                LocalTime.of(10, 0), null, Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY)));

        assertThat(crees).hasSize(2 + 3);
        assertThat(crees).extracting(d -> d.date().getDayOfWeek()).containsOnly(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY);
        assertThat(crees.get(0).heureDebut()).isEqualTo(LocalTime.of(9, 20));
    }

    @Test
    void lot_limiteLeNombreDeCreneaux_etLaPeriode() {
        when(medecinService.charger(1L)).thenReturn(medecin);
        LocalDate lundi = LocalDate.of(2027, 1, 11);
        assertThatThrownBy(() -> service.creerLot(1L, new CreneauxLotRequest(lundi, lundi.plusDays(10),
                LocalTime.of(8, 0), LocalTime.of(20, 0), 5, null))).isInstanceOf(RegleMetierException.class);
        assertThatThrownBy(() -> service.creerLot(1L, new CreneauxLotRequest(lundi, lundi.plusDays(200),
                LocalTime.of(8, 0), LocalTime.of(9, 0), 30, null))).isInstanceOf(RegleMetierException.class);
    }

    @Test
    void reserverUnCreneauPasse_estRefuse() {
        Disponibilite d = Disponibilite.builder().id(5L).medecin(medecin).date(LocalDate.of(2027, 1, 11))
                .heureDebut(LocalTime.of(7, 30)).heureFin(LocalTime.of(7, 50)).statut(StatutDisponibilite.LIBRE).build();
        when(repository.findWithMedecinById(5L)).thenReturn(Optional.of(d));
        when(utilisateurCourant.estService()).thenReturn(true);

        assertThatThrownBy(() -> service.changerStatut(5L, new ChangementStatutRequest(StatutDisponibilite.RESERVEE, 1L, null)))
                .isInstanceOf(RegleMetierException.class);
    }

    @Test
    void reserverUnCreneauBloque_estUnConflit() {
        Disponibilite d = Disponibilite.builder().id(5L).medecin(medecin).date(LocalDate.of(2027, 1, 12))
                .heureDebut(LocalTime.of(9, 0)).heureFin(LocalTime.of(9, 20)).statut(StatutDisponibilite.BLOQUEE).build();
        when(repository.findWithMedecinById(5L)).thenReturn(Optional.of(d));
        when(utilisateurCourant.estService()).thenReturn(true);

        assertThatThrownBy(() -> service.changerStatut(5L, new ChangementStatutRequest(StatutDisponibilite.RESERVEE, 1L, null)))
                .isInstanceOf(ConflitException.class);
        verifyNoInteractions(evenements);
    }

    @Test
    void annulationRecue_pourUnAutreRendezVous_neLibereRien() {
        Disponibilite d = Disponibilite.builder().id(5L).medecin(medecin).date(LocalDate.of(2027, 1, 12))
                .heureDebut(LocalTime.of(9, 0)).heureFin(LocalTime.of(9, 20))
                .statut(StatutDisponibilite.RESERVEE).rendezVousId(77L).build();
        when(repository.findById(5L)).thenReturn(Optional.of(d));

        service.appliquerEvenementRendezVous("rendezvous.annule", new RendezVousEvenement("ANNULE", 78L, 5L, 1L, "p"));
        assertThat(d.getStatut()).isEqualTo(StatutDisponibilite.RESERVEE);

        service.appliquerEvenementRendezVous("rendezvous.annule", new RendezVousEvenement("ANNULE", 77L, 5L, 1L, "p"));
        assertThat(d.getStatut()).isEqualTo(StatutDisponibilite.LIBRE);
        ArgumentCaptor<EvenementSortant> captor = ArgumentCaptor.forClass(EvenementSortant.class);
        verify(evenements).publishEvent(captor.capture());
        assertThat(captor.getValue().routingKey()).isEqualTo("disponibilite.liberee");
        assertThat(((DisponibiliteEvenement) captor.getValue().contenu()).rendezVousId()).isEqualTo(77L);
    }
}
