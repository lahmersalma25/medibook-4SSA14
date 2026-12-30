package tn.esprit.medibook.analytique;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Microservice partagé : transforme les événements des autres services en indicateurs et en conseils. */
@SpringBootApplication
public class AnalytiqueApplication {
    public static void main(String[] args) {
        SpringApplication.run(AnalytiqueApplication.class, args);
    }
}
