package tn.esprit.medibook.utilisateurs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class UtilisateurServiceTest {

    private final UtilisateurRepository repository = new UtilisateurRepository();
    private final UtilisateurService service = new UtilisateurService(repository);
    private final Dto.Creation creation = new Dto.Creation("Ben Ali", "Mouna", "Mouna@Test.tn", null, Role.PATIENT);

    @Test
    void unCompteCreeSeRetrouve() {
        Utilisateur u = service.creer(creation);
        assertThat(u.getEmail()).isEqualTo("mouna@test.tn");
        assertThat(service.trouver(u.getId())).isSameAs(u);
        assertThat(service.rechercher(Role.PATIENT, true, "mouna")).containsExactly(u);
    }

    @Test
    void unEmailDejaUtiliseEstRefuse() {
        service.creer(creation);
        assertThatThrownBy(() -> service.creer(creation)).hasMessageContaining("409");
    }

    @Test
    void unCompteInconnuDonne404() {
        assertThatThrownBy(() -> service.trouver(1L)).hasMessageContaining("404");
    }
}
