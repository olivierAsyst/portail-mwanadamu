package cd.asso.portail.user.service;

import cd.asso.portail.user.model.Utilisateur;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Service JWT — JJWT 0.12.x avec Spring Boot 4.
 * Génère les access tokens et refresh tokens.
 * Signé avec HMAC-SHA256 (HS256).
 */
@Service
@Slf4j
public class JwtService {

    @Value("${app.jwt.secret}")
    private String secret;

    @Value("${app.jwt.expiration-ms:86400000}")
    private long expirationMs;                  // 24h par défaut

    @Value("${app.jwt.refresh-expiration-ms:604800000}")
    private long refreshExpirationMs;           // 7 jours par défaut

    // ── Génération ────────────────────────────────────────────────────

    /**
     * Génère un access token JWT avec les claims personnalisés.
     *
     * Claims inclus :
     *  - sub     : username (identifiant Spring Security)
     *  - userId  : id de l'utilisateur
     *  - role    : rôle (ADMIN, MODERATEUR, MEMBRE, LECTEUR)
     *  - zone    : zone géographique (pour les alertes SMS ciblées)
     *  - email   : email de l'utilisateur
     *  - iat     : date d'émission (issued at)
     *  - exp     : date d'expiration
     *  - jti     : identifiant unique du token (JWT ID)
     */
    public String genererAccessToken(Utilisateur user) {
        return Jwts.builder()
            .subject(user.getUsername())
            .claims(Map.of(
                "userId", user.getId(),
                "role",   user.getRole().name(),
                "zone",   user.getZone() != null ? user.getZone() : "",
                "email",  user.getEmail()
            ))
            .id(UUID.randomUUID().toString())     // jti — unique par token
            .issuedAt(Date.from(Instant.now()))
            .expiration(Date.from(Instant.now().plusMillis(expirationMs)))
            .signWith(cleSecrete(), Jwts.SIG.HS256)
            .compact();
    }

    /**
     * Génère un refresh token — plus simple, pas de claims métier.
     * Utilisé uniquement pour générer un nouvel access token.
     */
    public String genererRefreshToken(Utilisateur user) {
        return Jwts.builder()
            .subject(user.getUsername())
            .claims(Map.of("type", "refresh"))
            .id(UUID.randomUUID().toString())
            .issuedAt(Date.from(Instant.now()))
            .expiration(Date.from(Instant.now().plusMillis(refreshExpirationMs)))
            .signWith(cleSecrete(), Jwts.SIG.HS256)
            .compact();
    }

    // ── Validation ────────────────────────────────────────────────────

    /** Valide le token et retourne les claims, ou Optional.empty() si invalide */
    public Optional<Claims> valider(String token) {
        try {
            Claims claims = Jwts.parser()
                .verifyWith(cleSecrete())
                .build()
                .parseSignedClaims(token)
                .getPayload();
            return Optional.of(claims);
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("[JWT] Token invalide : {}", e.getMessage());
            return Optional.empty();
        }
    }

    // ── Extraction ────────────────────────────────────────────────────

    public Optional<String> extraireUsername(String token) {
        return valider(token).map(Claims::getSubject);
    }

    public Optional<String> extraireRole(String token) {
        return valider(token).map(c -> c.get("role", String.class));
    }

    public Optional<Long> extraireUserId(String token) {
        return valider(token).map(c -> c.get("userId", Long.class));
    }

    public boolean estExpire(String token) {
        return valider(token)
            .map(c -> c.getExpiration().before(Date.from(Instant.now())))
            .orElse(true);
    }

    public boolean estRefreshToken(String token) {
        return valider(token)
            .map(c -> "refresh".equals(c.get("type", String.class)))
            .orElse(false);
    }

    public long getExpirationMs() { return expirationMs; }

    // ── Utilitaire ────────────────────────────────────────────────────

    private SecretKey cleSecrete() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }
}
