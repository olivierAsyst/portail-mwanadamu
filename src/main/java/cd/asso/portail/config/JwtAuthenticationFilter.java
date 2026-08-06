package cd.asso.portail.config;

import cd.asso.portail.user.service.JwtService;
import cd.asso.portail.user.service.UserDetailsServiceImpl;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Filtre JWT — Spring Boot 4 / Spring Security 7.
 * Délègue la validation au JwtService.
 * Charge l'utilisateur complet depuis UserDetailsServiceImpl pour vérifier
 * isEnabled() et isAccountNonLocked() à chaque requête.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService            jwtService;
    private final UserDetailsServiceImpl userDetailsService;

    @Override
    protected void doFilterInternal(
        @NonNull HttpServletRequest  request,
        @NonNull HttpServletResponse response,
        @NonNull FilterChain         chain
    ) throws ServletException, IOException {

        final String authHeader = request.getHeader("Authorization");

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            chain.doFilter(request, response);
            return;
        }

        final String token = authHeader.substring(7);

        jwtService.valider(token).ifPresentOrElse(
            claims -> authentifier(claims, request),
            ()     -> log.debug("[JWT] Token invalide ou expiré")
        );

        chain.doFilter(request, response);
    }

    private void authentifier(Claims claims, HttpServletRequest request) {
        String username = claims.getSubject();

        if (username == null
            || SecurityContextHolder.getContext().getAuthentication() != null) {
            return;
        }

        try {
            UserDetails userDetails = userDetailsService.loadUserByUsername(username);

            if (!userDetails.isEnabled()) {
                log.warn("[JWT] Compte désactivé : {}", username);
                return;
            }
            if (!userDetails.isAccountNonLocked()) {
                log.warn("[JWT] Compte verrouillé : {}", username);
                return;
            }

            var authToken = new UsernamePasswordAuthenticationToken(
                userDetails, null, userDetails.getAuthorities()
            );
            authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authToken);

        } catch (Exception e) {
            log.warn("[JWT] Impossible d'authentifier '{}' : {}", username, e.getMessage());
        }
    }

    @Override
    protected boolean shouldNotFilter(@NonNull HttpServletRequest request) {
        String path = request.getServletPath();
        return path.startsWith("/auth/login")
            || path.startsWith("/auth/inscription")
            || path.startsWith("/auth/refresh")
            || path.startsWith("/auth/verifier-email")
            || path.startsWith("/auth/reset-password")
            || path.equals("/actuator/health");
    }
}
