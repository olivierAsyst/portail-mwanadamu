package cd.asso.portail.user.dto;

import cd.asso.portail.user.model.Role;
import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.*;

import java.time.LocalDateTime;

// ================================================================
// DTOs Utilisateur — Records Java 21, immutables
// ================================================================

/** Réponse générique pour les opérations sans corps de retour */
public record MessageResponse(String message) {}
