package tn.esprit.medibook.medecins.messaging;

/** Événement applicatif interne, publié vers RabbitMQ seulement après le commit de la transaction. */
public record EvenementSortant(String routingKey, Object contenu) {
}
