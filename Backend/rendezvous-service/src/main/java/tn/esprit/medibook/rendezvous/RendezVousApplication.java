package tn.esprit.medibook.rendezvous;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@org.springframework.cloud.openfeign.EnableFeignClients
@SpringBootApplication
public class RendezVousApplication {
    public static void main(String[] args) {
        SpringApplication.run(RendezVousApplication.class, args);
    }
}
