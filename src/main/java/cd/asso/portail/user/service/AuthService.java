package cd.asso.portail.user.service;

import cd.asso.portail.user.dto.LoginRequest;
import cd.asso.portail.user.dto.LoginResponse;
import cd.asso.portail.user.dto.UtilisateurDto;
import cd.asso.portail.user.mapper.UserMapper;
import cd.asso.portail.user.model.Utilisateur;
import cd.asso.portail.user.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;

/**
 * Service d'authentification — Spring Boot 4 / Spring Security 7.
 *
 * Flux complet :
 *  1. login()       → valide credentials, génère access + refresh tokens
 *  2. rafraichir()  → nouveau access token depuis refresh token valide
 *  3. me()          → profil de l'utilisateur connecté
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final AuthenticationManager authManager;
    private final UserRepository        repo;
    private final UserMapper            mapper;
    private final JwtService            jwtService;

    // ── Connexion ────────────────────────────────────────────────────

    /**
     * Authentifie un utilisateur et retourne les tokens JWT.
     *
     * Spring Security 7 appelle UserDetailsService.loadUserByUsername(),
     * puis vérifie le mot de passe avec BCrypt.
     * isEnabled(), isAccountNonLocked() etc. sont vérifiés automatiquement.
     */
    @Transactional
    public LoginResponse login(LoginRequest req, HttpServletRequest httpReq) {
        try {
            // Spring Security gère : chargement user + vérif password + isEnabled + isAccountNonLocked
            authManager.authenticate(
                new UsernamePasswordAuthenticationToken(req.username(), req.password())
            );
        } catch (BadCredentialsException e) {
            // Incrémenter le compteur d'échecs en base
            repo.findByUsernameOrEmail(req.username(), req.username())
                .ifPresent(u -> {
                    repo.incrementerEchecs(u.getId());
                    log.warn("[Auth] Échec connexion #{} — tentative {}/5",
                        u.getId(), u.getTentativesEchec() + 1);
                });
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                "Identifiants incorrects");
        } catch (LockedException e) {
            throw new ResponseStatusException(HttpStatus.LOCKED,
                "Compte verrouillé après trop d'échecs. Réessayez dans 30 minutes.");
        } catch (DisabledException e) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Compte inactif. Vérifiez votre email ou contactez un administrateur.");
        }

        // Credentials valides — charger l'entité complète
        Utilisateur user = repo.findByUsernameOrEmail(req.username(), req.username())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                "Utilisateur non trouvé"));

        // Enregistrer la connexion réussie (IP + timestamp + reset échecs)
        String ip = extraireIp(httpReq);
        repo.enregistrerConnexion(user.getId(), LocalDateTime.now(), ip);

        // Générer les tokens
        String accessToken  = jwtService.genererAccessToken(user);
        String refreshToken = jwtService.genererRefreshToken(user);

        log.info("[Auth] Connexion réussie : {} (IP: {})", user.getUsername(), ip);

        return new LoginResponse(
            accessToken,
            refreshToken,
            jwtService.getExpirationMs(),
            mapper.toDto(user)
        );
    }

    // ── Rafraîchissement du token ────────────────────────────────────

    /**
     * Génère un nouvel access token depuis un refresh token valide.
     * Vérifie que c'est bien un token de type "refresh" et qu'il n'est pas expiré.
     */
    public LoginResponse rafraichir(String refreshToken) {
        if (!jwtService.estRefreshToken(refreshToken)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                "Token de rafraîchissement invalide");
        }

        String username = jwtService.extraireUsername(refreshToken)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                "Token de rafraîchissement invalide ou expiré"));

        Utilisateur user = repo.findByUsername(username)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                "Utilisateur non trouvé"));

        if (!user.isEnabled() || !user.isAccountNonLocked()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Compte désactivé ou verrouillé");
        }

        String nouveauAccessToken = jwtService.genererAccessToken(user);
        log.debug("[Auth] Token rafraîchi : {}", user.getUsername());

        return new LoginResponse(
            nouveauAccessToken,
            refreshToken,           // On réutilise le même refresh token
            jwtService.getExpirationMs(),
            mapper.toDto(user)
        );
    }

    // ── Profil connecté ──────────────────────────────────────────────

    public UtilisateurDto me(String username) {
        return repo.findByUsername(username)
            .map(mapper::toDto)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Utilisateur non trouvé"));
    }

    // ── Utilitaire ────────────────────────────────────────────────────

    private String extraireIp(HttpServletRequest req) {
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isEmpty()) {
            return xff.split(",")[0].trim(); // Prendre la première IP (client original)
        }
        return req.getRemoteAddr();
    }
}
