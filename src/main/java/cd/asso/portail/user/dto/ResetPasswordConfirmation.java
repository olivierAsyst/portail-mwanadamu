package cd.asso.portail.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size; /** Requête de réinitialisation de mot de passe (confirmation avec token) */
public record ResetPasswordConfirmation(

    @NotBlank String token,

    @NotBlank
    @Size(min = 8, max = 100)
    @Pattern(
        regexp  = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&._-]).{8,}$",
        message = "Le mot de passe doit contenir minuscule, majuscule, chiffre et caractère spécial"
    )
    String nouveauPassword
) {}
