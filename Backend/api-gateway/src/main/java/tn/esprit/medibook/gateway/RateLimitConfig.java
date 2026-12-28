package tn.esprit.medibook.gateway;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

@Configuration
@EnableConfigurationProperties(RateLimitProperties.class)
public class RateLimitConfig {

    @Bean
    @Primary
    ProfilRateLimiter profilRateLimiter(RateLimitProperties proprietes) {
        return new ProfilRateLimiter(proprietes);
    }

    @Bean
    @Primary
    ProfilKeyResolver profilKeyResolver() {
        return new ProfilKeyResolver();
    }
}
