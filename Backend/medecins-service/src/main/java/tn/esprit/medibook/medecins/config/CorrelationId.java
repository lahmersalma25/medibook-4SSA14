package tn.esprit.medibook.medecins.config;

/** Identifiant de corrélation propagé de bout en bout (Gateway -> services -> RabbitMQ). */
public final class CorrelationId {
    public static final String HEADER = "X-Correlation-Id";
    public static final String MDC_KEY = "correlationId";
    public static final String AMQP_HEADER = "x-correlation-id";

    private CorrelationId() {
    }
}
