package cd.asso.portail;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.client.RestClient;
import org.springframework.context.annotation.Bean;

/**
 * Point d'entrée — Portail Communautaire RDC Est
 * Spring Boot 4.0.5 | Spring Framework 7 | Java 21
 */
@SpringBootApplication
@EnableCaching
@EnableAsync
@EnableScheduling
@EnableJpaRepositories
public class PortailApplication {

    public static void main(String[] args) {
        SpringApplication.run(PortailApplication.class, args);
    }

    /**
     * RestClient Spring Framework 7 — remplace RestTemplate.
     * Utilisé par SmsService pour les appels HTTP vers Kannel.
     * API fluente, supporte la programmation réactive si nécessaire.
     */
    @Bean
    public RestClient restClient() {
        return RestClient.builder()
            .defaultHeader("Accept", "text/plain")
            .build();
    }
}
