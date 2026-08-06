package cd.asso.portail.user.dto;

import cd.asso.portail.user.model.Role;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDateTime; /** Réponse profil personnel (ce que l'utilisateur voit de lui-même) */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProfilDto(
    Long          id,
    String        username,
    String        email,
    String        nomComplet,
    String        telephone,
    String        zone,
    Role          role,
    boolean       emailVerifie,
    LocalDateTime creeLe,
    LocalDateTime derniereConnexion
) {}
