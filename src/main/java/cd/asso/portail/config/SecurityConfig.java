package cd.asso.portail.config;

import cd.asso.portail.user.service.UserDetailsServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Configuration Spring Security 7 — Spring Boot 4.0.5.
 *
 * Architecture :
 *  - Stateless JWT — aucune session HTTP
 *  - DaoAuthenticationProvider : charge les users via UserDetailsServiceImpl
 *  - JwtAuthenticationFilter : valide le Bearer token sur chaque requête
 *  - @EnableMethodSecurity : active @PreAuthorize dans les controllers
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtFilter;
    private final UserDetailsServiceImpl  userDetailsService;
    private final CorsProperties corsProperties;

//    @Value("${app.cors.allowed-origins}")
//    private List<String> allowedOrigins;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        return http
            .csrf(AbstractHttpConfigurer::disable)
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authenticationProvider(authenticationProvider())
            .authorizeHttpRequests(auth -> auth
                // Auth publique
                .requestMatchers(HttpMethod.POST, "/auth/login").permitAll()
                .requestMatchers(HttpMethod.POST, "/auth/inscription").permitAll()
                .requestMatchers(HttpMethod.POST, "/auth/refresh").permitAll()
                .requestMatchers(HttpMethod.GET,  "/auth/verifier-email").permitAll()
                .requestMatchers(HttpMethod.POST, "/auth/reset-password").permitAll()
                .requestMatchers(HttpMethod.POST, "/auth/reset-password/confirmer").permitAll()
                // Annuaire public
                .requestMatchers(HttpMethod.GET,  "/annuaire").permitAll()
                .requestMatchers(HttpMethod.GET,  "/annuaire/sync").permitAll()
                .requestMatchers(HttpMethod.GET,  "/annuaire/proximite").permitAll()
                .requestMatchers(HttpMethod.GET,  "/annuaire/export/pdf").permitAll()
                .requestMatchers(HttpMethod.GET,  "/annuaire/{slug}").permitAll()
                .requestMatchers(HttpMethod.POST, "/annuaire").permitAll()
                // Signalements publics
                .requestMatchers(HttpMethod.GET,  "/signalements/carte", "/signalements/proximite").permitAll()
                .requestMatchers(HttpMethod.POST, "/signalements").permitAll()
                // Admin users
                .requestMatchers("/admin/users/**").hasRole("ADMIN")
                // Modération
                .requestMatchers("/annuaire/moderation/**").hasAnyRole("ADMIN", "MODERATEUR")
                .requestMatchers(HttpMethod.PATCH, "/annuaire/*/approuver").hasAnyRole("ADMIN", "MODERATEUR")
                .requestMatchers(HttpMethod.PATCH, "/annuaire/*/rejeter").hasAnyRole("ADMIN", "MODERATEUR")
                .requestMatchers(HttpMethod.PATCH, "/annuaire/*/archiver").hasAnyRole("ADMIN", "MODERATEUR")
                .requestMatchers(HttpMethod.PATCH, "/annuaire/*/verifier").hasAnyRole("ADMIN", "MODERATEUR")
                // Swagger & Actuator
                .requestMatchers("/actuator/health").permitAll()
                .requestMatchers("/swagger-ui/**", "/v3/api-docs/**", "/api-docs/**").permitAll()
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
            .build();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        var provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        provider.setHideUserNotFoundExceptions(true);
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) {
        return config.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        var config = new CorsConfiguration();
        config.setAllowedOrigins(corsProperties.getAllowedOrigins());
        config.setAllowedMethods(List.of(corsProperties.getAllowedMethods().split(",")));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(corsProperties.isAllowCredentials());
        config.setMaxAge(corsProperties.getMaxAge());
        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}