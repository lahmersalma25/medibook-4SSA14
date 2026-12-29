package tn.esprit.medibook.utilisateurs;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class UtilisateursApplication {
    public static void main(String[] args) {
        SpringApplication.run(UtilisateursApplication.class, args);
    }
}
