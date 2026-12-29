package tn.esprit.medibook.utilisateurs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class UtilisateurServiceTest {

    private final UtilisateurRepository repository = mock();
    private final KeycloakClient keycloak = mock();
    private final EvenementPublisher evenements = mock();
    private final UtilisateurService service = new UtilisateurService(repository, keycloak, evenements);

    private final UUID id = UUID.randomUUID();
    private final Long numero = 1000L;
    private final UUID admin = UUID.randomUUID();
    private final Dto.Inscription inscription =
            new Dto.Inscription("Ben Ali", "Mouna", "Mouna@Test.tn", null, "motdepasse");

    @Test
    void uneInscriptionCreeToujoursUnPatient() {
        when(repository.prochainId()).thenReturn(numero);
        when(keycloak.creer(any(), any())).thenReturn(id);
        when(repository.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));

        Utilisateur u = service.inscrire(inscription);

        assertThat(u.getRole()).isEqualTo(Role.PATIENT);
        assertThat(u.getEmail()).isEqualTo("mouna@test.tn");
        assertThat(u.getId()).isEqualTo(numero);
        assertThat(u.getKeycloakId()).isEqualTo(id);
        verify(keycloak).creer(argThat(c -> c.role() == Role.PATIENT), eq(numero));
    }

    @Test
    void unEmailDejaUtiliseNeTouchePasKeycloak() {
        when(repository.existsByEmailIgnoreCase("Mouna@Test.tn")).thenReturn(true);
        assertThatThrownBy(() -> service.inscrire(inscription)).hasMessageContaining("409");
        verifyNoInteractions(keycloak);
    }

    @Test
    void siLaBaseRefuseLeCompteKeycloakEstSupprime() {
        when(repository.prochainId()).thenReturn(numero);
        when(keycloak.creer(any(), any())).thenReturn(id);
        when(repository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("doublon"));
        assertThatThrownBy(() -> service.inscrire(inscription)).hasMessageContaining("409");
        verify(keycloak).supprimer(id);
    }

    @Test
    void desactiverUnCompteFermeSesSessionsEtPublieLEvenement() {
        Utilisateur u = new Utilisateur(numero, id, "N", "P", "e@t.tn", null, Role.PATIENT);
        when(repository.findById(numero)).thenReturn(Optional.of(u));
        when(repository.saveAndFlush(u)).thenReturn(u);

        assertThat(service.changerStatut("1000", false, admin).isActif()).isFalse();
        verify(evenements).compteFerme(u);
    }

    @Test
    void unCompteSeTrouveParNumeroOuParUuidKeycloak() {
        Utilisateur u = new Utilisateur(numero, id, "N", "P", "e@t.tn", null, Role.PATIENT);
        when(repository.findById(numero)).thenReturn(Optional.of(u));
        when(repository.findByKeycloakId(id)).thenReturn(Optional.of(u));

        assertThat(service.trouver("1000")).isSameAs(u);
        assertThat(service.trouver(id.toString())).isSameAs(u);
        assertThatThrownBy(() -> service.trouver("1001")).hasMessageContaining("404");
        assertThatThrownBy(() -> service.trouver("abc")).hasMessageContaining("400");
        assertThatThrownBy(() -> service.trouver("99999999999999999999")).hasMessageContaining("400");
    }

    @Test
    void unAdminNePeutPasSeSupprimer() {
        when(repository.findByKeycloakId(admin)).thenReturn(
                Optional.of(new Utilisateur(numero, admin, "N", "P", "e@t.tn", null, Role.ADMIN)));
        assertThatThrownBy(() -> service.supprimer(admin.toString(), admin)).hasMessageContaining("409");
        verify(repository, never()).delete(any());
    }
}
