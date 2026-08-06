package cd.asso.portail.user.dto;

import cd.asso.portail.user.model.Role;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDateTime; /** Réponse admin — inclut les champs de sécurité */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record UtilisateurAdminDto(
    Long          id,
    String        username,
    String        email,
    String        nomComplet,
    String        telephone,
    String        zone,
    Role          role,
    boolean       actif,
    boolean       emailVerifie,
    boolean       compteVerrouille,
    int           tentativesEchec,
    LocalDateTime verrouilleLE,
    LocalDateTime creeLe,
    LocalDateTime modifieLe,
    LocalDateTime derniereConnexion,
    String        derniereConnexionIp
) {}
