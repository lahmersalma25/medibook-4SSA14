package com.medibook.dossierspatients.clients;

import com.medibook.dossierspatients.clients.dto.MedecinDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Client Feign vers medecins-service (route /api/medecins présentée par l'équipe). */
@FeignClient(name = "medecins-service")
public interface MedecinClient {

    @GetMapping("/api/medecins/{id}")
    MedecinDto getMedecinById(@PathVariable("id") Long id);
}
