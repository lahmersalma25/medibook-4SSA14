package tn.esprit.medibook.rendezvous;

import java.time.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.http.HttpStatus.*;

class CompensationTest {
    @Test void reservationIncertaine() {
        var distant = mock(ServicesDistants.class);
        var depot = mock(RendezVousRepository.class);
        var service = new RendezVousService(depot, distant, mock(Evenements.class), null);
        var demande = new Dto.Demande(1L, 3L, "Contrôle");
        when(distant.verifier(demande)).thenReturn(new Dto.Reservation(1L, "Lina Mansour", 2L, 3L,
                LocalDate.now().plusDays(1), LocalTime.NOON, LocalTime.of(13,0)));
        doThrow(new ResponseStatusException(SERVICE_UNAVAILABLE)).when(distant).reserver(any());
        var erreur = assertThrows(ResponseStatusException.class, () -> service.creer(demande));
        assertEquals(SERVICE_UNAVAILABLE, erreur.getStatusCode());
        var ordre = inOrder(depot, distant);
        ordre.verify(depot).saveAndFlush(any());
        ordre.verify(distant).reserver(any());
        ordre.verify(distant).liberer(any());
        ordre.verify(depot).delete(any(RendezVous.class));
    }
}
