package cd.asso.portail.user.dto;

import cd.asso.portail.user.model.Role;
import jakarta.validation.constraints.Size; /** Requête de mise à jour par l'admin */
public record UpdateUserRequest(

    @Size(max = 100)
    String nomComplet,

    String telephone,

    @Size(max = 100)
    String zone,

    Role    role,
    Boolean actif
) {}
