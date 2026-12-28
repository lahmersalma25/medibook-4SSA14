package tn.esprit.medibook.medecins.config;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.filter.ShallowEtagHeaderFilter;

/**
 * Contrainte REST « mise en cache » (chapitre 2) : chaque GET renvoie un ETag ; le client qui le renvoie
 * dans If-None-Match reçoit 304 Not Modified sans corps (bande passante économisée, ex. référentiel des
 * spécialités consulté à chaque écran). Spring Security impose Cache-Control: no-cache, ce qui oblige
 * justement le client à revalider avec cet ETag plutôt qu'à servir une copie périmée.
 */
@Configuration
public class HttpCacheConfig {

    @Bean
    FilterRegistrationBean<ShallowEtagHeaderFilter> etagFilter() {
        FilterRegistrationBean<ShallowEtagHeaderFilter> registration =
                new FilterRegistrationBean<>(new ShallowEtagHeaderFilter());
        registration.addUrlPatterns("/api/*");
        registration.setName("etagFilter");
        return registration;
    }
}
