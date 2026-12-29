package com.medibook.dossierspatients.clients;

import com.medibook.dossierspatients.clients.dto.UtilisateurDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Client Feign vers utilisateurs-service (nom Eureka, résolu par Spring Cloud LoadBalancer). */
@FeignClient(name = "utilisateurs-service")
public interface UtilisateurClient {

    @GetMapping("/api/utilisateurs/{id}")
    UtilisateurDto getUtilisateurById(@PathVariable("id") Long id);
}
