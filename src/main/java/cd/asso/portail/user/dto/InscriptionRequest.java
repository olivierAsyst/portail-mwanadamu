package cd.asso.portail.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size; /** Requête d'inscription publique */
public record InscriptionRequest(

    @NotBlank(message = "Le nom d'utilisateur est obligatoire")
    @Size(min = 3, max = 50, message = "Le nom doit faire entre 3 et 50 caractères")
    @Pattern(
        regexp  = "^[a-zA-Z0-9._-]+$",
        message = "Caractères autorisés : lettres, chiffres, point, tiret, underscore"
    )
    String username,

    @NotBlank(message = "L'email est obligatoire")
    @Email(message = "Email invalide")
    @Size(max = 150)
    String email,

    @NotBlank(message = "Le mot de passe est obligatoire")
    @Size(min = 8, max = 100, message = "Le mot de passe doit faire au moins 8 caractères")
    @Pattern(
        regexp  = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&._-]).{8,}$",
        message = "Le mot de passe doit contenir au moins une minuscule, une majuscule, un chiffre et un caractère spécial"
    )
    String password,

    @Size(max = 100)
    String nomComplet,

    @Pattern(regexp = "^[\\+]?[(]?[0-9]{3}[)]?[-\\s\\.]?[0-9]{3}[-\\s\\.]?[0-9]{4,6}$",
             message = "Numéro de téléphone invalide")
    String telephone,

    @Size(max = 100)
    String zone
) {}
