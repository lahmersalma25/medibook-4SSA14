package tn.esprit.medibook.utilisateurs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class UtilisateurServiceTest {

    private final UtilisateurRepository repository = mock();
    private final EvenementPublisher evenements = mock();
    private final UtilisateurService service = new UtilisateurService(repository, evenements);
    private final Dto.Creation creation = new Dto.Creation("Ben Ali", "Mouna", "Mouna@Test.tn", null, Role.PATIENT);

    @Test
    void unCompteEstCreeAvecLeProchainNumero() {
        when(repository.prochainId()).thenReturn(1000L);
        when(repository.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));

        Utilisateur u = service.creer(creation);

        assertThat(u.getId()).isEqualTo(1000L);
        assertThat(u.getEmail()).isEqualTo("mouna@test.tn");
    }

    @Test
    void unEmailDejaUtiliseEstRefuse() {
        when(repository.existsByEmailIgnoreCase("Mouna@Test.tn")).thenReturn(true);
        assertThatThrownBy(() -> service.creer(creation)).hasMessageContaining("409");
    }

    @Test
    void deuxCreationsSimultaneesDonnentUnConflit() {
        when(repository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("doublon"));
        assertThatThrownBy(() -> service.creer(creation)).hasMessageContaining("409");
    }

    @Test
    void desactiverUnComptePublieLEvenement() {
        Utilisateur u = new Utilisateur(1000L, "N", "P", "e@t.tn", null, Role.PATIENT);
        when(repository.findById(1000L)).thenReturn(Optional.of(u));
        when(repository.saveAndFlush(u)).thenReturn(u);

        assertThat(service.changerStatut(1000L, false).isActif()).isFalse();
        verify(evenements).compteFerme(u);
    }
}
