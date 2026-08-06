package cd.asso.portail.user.dto;

import cd.asso.portail.user.model.Role;
import jakarta.validation.constraints.*; /** Requête de création par l'admin */
public record CreateUserRequest(

    @NotBlank
    @Size(min = 3, max = 50)
    @Pattern(regexp = "^[a-zA-Z0-9._-]+$")
    String username,

    @NotBlank
    @Email
    String email,

    @NotBlank
    @Size(min = 8, max = 100)
    String password,

    @Size(max = 100)
    String nomComplet,

    String telephone,

    @Size(max = 100)
    String zone,

    @NotNull
    Role role
) {}
