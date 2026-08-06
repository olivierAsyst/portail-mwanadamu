package cd.asso.portail.user.dto;

import jakarta.validation.constraints.NotBlank; /** Requête de connexion */
public record LoginRequest(

    @NotBlank(message = "L'identifiant est obligatoire")
    String username,

    @NotBlank(message = "Le mot de passe est obligatoire")
    String password
) {}
