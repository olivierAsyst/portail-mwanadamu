package cd.asso.portail.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.time.Instant;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Gestionnaire global des exceptions — Spring Boot 4 / Spring Framework 7.
 *
 * Utilise ProblemDetail (RFC 7807) — standard HTTP API Problem Reports.
 * Intégré nativement dans Spring Framework 6+ et supporté par Spring Boot 4.
 *
 * Format de réponse :
 * {
 *   "type"    : "https://portail.cd/errors/validation",
 *   "title"   : "Validation échouée",
 *   "status"  : 400,
 *   "detail"  : "3 champ(s) invalide(s)",
 *   "instance": "/api/annuaire",
 *   "timestamp": "2025-...",
 *   "erreurs" : { "nom": "Le nom est obligatoire", ... }
 * }
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    private static final String BASE_URI = "https://portail.ton-association.cd/errors";

    // ── Validation Jakarta Bean Validation (@Valid) ────────────────────

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> erreurs = ex.getBindingResult().getFieldErrors().stream()
            .collect(Collectors.toMap(
                FieldError::getField,
                f -> f.getDefaultMessage() != null ? f.getDefaultMessage() : "Valeur invalide",
                (a, b) -> a   // En cas de champs dupliqués, garder le premier message
            ));

        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
            HttpStatus.BAD_REQUEST,
            erreurs.size() + " champ(s) invalide(s)"
        );
        pd.setType(URI.create(BASE_URI + "/validation"));
        pd.setTitle("Validation échouée");
        pd.setProperty("erreurs",   erreurs);
        pd.setProperty("timestamp", Instant.now().toString());

        return ResponseEntity.badRequest().body(pd);
    }

    // ── ResponseStatusException (nos exceptions métier) ───────────────

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> handleResponseStatus(ResponseStatusException ex) {
        HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
        if (status == null) status = HttpStatus.INTERNAL_SERVER_ERROR;

        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, ex.getReason());
        pd.setType(URI.create(BASE_URI + "/" + status.name().toLowerCase()));
        pd.setTitle(status.getReasonPhrase());
        pd.setProperty("timestamp", Instant.now().toString());

        // Log uniquement les erreurs serveur
        if (status.is5xxServerError()) {
            log.error("[HTTP {}] {}", status.value(), ex.getReason(), ex);
        }

        return ResponseEntity.status(status).body(pd);
    }

    // ── Spring Security ───────────────────────────────────────────────

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDenied(AccessDeniedException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
            HttpStatus.FORBIDDEN,
            "Vous n'avez pas les permissions nécessaires pour cette action"
        );
        pd.setType(URI.create(BASE_URI + "/forbidden"));
        pd.setTitle("Accès refusé");
        pd.setProperty("timestamp", Instant.now().toString());
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(pd);
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ProblemDetail> handleBadCredentials(BadCredentialsException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
            HttpStatus.UNAUTHORIZED, "Identifiants incorrects"
        );
        pd.setType(URI.create(BASE_URI + "/unauthorized"));
        pd.setTitle("Non autorisé");
        pd.setProperty("timestamp", Instant.now().toString());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(pd);
    }

    @ExceptionHandler(LockedException.class)
    public ResponseEntity<ProblemDetail> handleLocked(LockedException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
            HttpStatus.LOCKED,
            "Compte verrouillé après trop de tentatives échouées. Réessayez dans 30 minutes."
        );
        pd.setType(URI.create(BASE_URI + "/locked"));
        pd.setTitle("Compte verrouillé");
        pd.setProperty("timestamp", Instant.now().toString());
        return ResponseEntity.status(HttpStatus.LOCKED).body(pd);
    }

    // ── Erreurs inattendues ───────────────────────────────────────────

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleGeneric(Exception ex) {
        log.error("[Erreur inattendue] {}", ex.getMessage(), ex);

        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "Une erreur inattendue s'est produite. Contactez l'administrateur."
        );
        pd.setType(URI.create(BASE_URI + "/internal-error"));
        pd.setTitle("Erreur interne du serveur");
        pd.setProperty("timestamp", Instant.now().toString());

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(pd);
    }
}
