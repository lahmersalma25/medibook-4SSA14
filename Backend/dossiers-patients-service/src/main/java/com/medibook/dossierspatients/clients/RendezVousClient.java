package com.medibook.dossierspatients.clients;

import com.medibook.dossierspatients.clients.dto.RendezVousDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Client Feign vers rendezvous-service (route /api/rendezvous présentée par l'équipe). */
@FeignClient(name = "rendezvous-service")
public interface RendezVousClient {

    @GetMapping("/api/rendezvous/{id}")
    RendezVousDto getRendezVousById(@PathVariable("id") Long id);
}
