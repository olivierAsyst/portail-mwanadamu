package cd.asso.portail.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank; /** Requête de réinitialisation de mot de passe (demande) */
public record ResetPasswordDemande(
    @NotBlank @Email String email
) {}
