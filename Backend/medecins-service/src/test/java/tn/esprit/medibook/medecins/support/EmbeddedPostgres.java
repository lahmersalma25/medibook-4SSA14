package tn.esprit.medibook.medecins.support;

import java.io.IOException;
import java.io.UncheckedIOException;

/**
 * Un vrai serveur PostgreSQL (binaires officiels) démarré une seule fois pour toute la suite de tests :
 * les migrations Flyway et les requêtes JPA sont validées sur le même SGBD qu'en production.
 */
public final class EmbeddedPostgres {

    private static io.zonky.test.db.postgres.embedded.EmbeddedPostgres instance;

    private EmbeddedPostgres() {
    }

    public static synchronized String jdbcUrl() {
        if (instance == null) {
            try {
                instance = io.zonky.test.db.postgres.embedded.EmbeddedPostgres.builder().start();
                Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                    try {
                        instance.close();
                    } catch (IOException ignored) {
                        // arrêt de la JVM
                    }
                }));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return instance.getJdbcUrl("postgres", "postgres");
    }
}
