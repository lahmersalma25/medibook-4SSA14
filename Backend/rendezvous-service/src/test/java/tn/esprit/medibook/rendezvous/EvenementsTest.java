package tn.esprit.medibook.rendezvous;

import com.fasterxml.jackson.databind.*;
import java.time.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class EvenementsTest {
    @Test void suiviMedical() throws Exception {
        Publications file = mock(Publications.class);
        ObjectMapper json = new ObjectMapper().findAndRegisterModules()
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        var evenements = new Evenements(file, mock(RabbitTemplate.class), json);
        RendezVous r = new RendezVous();
        r.id = 12L;
        r.patientId = 1L;
        r.medecinId = 23L;
        r.statut = Statut.TERMINE;
        r.date = LocalDate.of(2026,1,1);
        r.heureDebut = LocalTime.NOON;
        evenements.publier(r, "termine");
        var capture = ArgumentCaptor.forClass(Publication.class);
        verify(file).save(capture.capture());
        assertEquals("rendezvous.termine", capture.getValue().cle);
        var evt = json.readTree(capture.getValue().contenu);
        assertEquals(12L, evt.get("rendezVousId").asLong());
        assertEquals("TERMINE", evt.get("statut").asText());
        assertEquals(r.date.atTime(r.heureDebut), LocalDateTime.parse(evt.get("dateRendezVous").asText()));
        assertNotNull(LocalDateTime.parse(evt.get("occurredAt").asText()));
    }
}
