package tn.esprit.medibook.medecins;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * MediBook - Microservice "Médecins et Disponibilités".
 * <p>
 * Bounded context : profils des praticiens, spécialités et créneaux de disponibilité.
 * Il est le seul propriétaire de ces données (base PostgreSQL dédiée).
 */
@SpringBootApplication
@EnableDiscoveryClient
@EnableFeignClients
@ConfigurationPropertiesScan
public class MedecinsServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(MedecinsServiceApplication.class, args);
    }
}
