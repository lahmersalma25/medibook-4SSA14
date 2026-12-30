package com.medibook.dossierspatients.events;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Indicateur métier pour Prometheus et Grafana : nombre de consultations ajoutées.
 * Un simple total, sans identifiant de patient ni donnée médicale.
 */
@Component
public class ConsultationMetrics {

    private final Counter consultationsAjoutees;

    public ConsultationMetrics(MeterRegistry registry) {
        this.consultationsAjoutees = Counter.builder("medibook.consultations.ajoutees")
                .description("Consultations enregistrées depuis le démarrage du service")
                .register(registry);
    }

    /** Compté après le commit : une consultation annulée n'est jamais comptée. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void compter(ConsultationAjouteeEvent event) {
        consultationsAjoutees.increment();
    }
}
