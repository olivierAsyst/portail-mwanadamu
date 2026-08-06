package cd.asso.portail.user.dto;

import cd.asso.portail.user.model.Role;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDateTime; /** Réponse publique — jamais de mot de passe ni token exposé */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record UtilisateurDto(
    Long          id,
    String        username,
    String        email,
    String        nomComplet,
    String        telephone,
    String        zone,
    Role          role,
    boolean       actif,
    boolean       emailVerifie,
    LocalDateTime creeLe,
    LocalDateTime modifieLe,
    LocalDateTime derniereConnexion
) {}
