package cd.asso.portail.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.web.config.EnableSpringDataWebSupport;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Configuration MVC Spring Boot 4.
 *
 * @EnableSpringDataWebSupport : active la sérialisation Spring Data Page
 * en JSON propre (pageSerializationMode = VIA_DTO) — évite les wrappers
 * verbeux et produit un JSON standard avec content, totalElements, etc.
 */
@Configuration
@EnableSpringDataWebSupport(
    pageSerializationMode = EnableSpringDataWebSupport.PageSerializationMode.VIA_DTO
)
public class WebConfig implements WebMvcConfigurer {

    /**
     * Configuration CORS au niveau MVC.
     * Complète la configuration SecurityConfig pour les requêtes non filtrées.
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
            .allowedOriginPatterns("*")
            .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
            .allowedHeaders("*")
            .allowCredentials(true)
            .maxAge(3600);
    }
}
