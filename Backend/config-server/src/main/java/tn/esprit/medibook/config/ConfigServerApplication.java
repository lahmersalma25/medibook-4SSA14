package tn.esprit.medibook.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.config.server.EnableConfigServer;

/**
 * Configuration centralisée par service et par profil : http://localhost:8888/{application}/{profil}
 * Backend "native" (fichiers du classpath) ; en production on pointerait vers un dépôt Git.
 */
@SpringBootApplication
@EnableConfigServer
public class ConfigServerApplication {
    public static void main(String[] args) {
        SpringApplication.run(ConfigServerApplication.class, args);
    }
}
