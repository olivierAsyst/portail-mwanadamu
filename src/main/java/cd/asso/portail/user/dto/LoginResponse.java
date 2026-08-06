package cd.asso.portail.user.dto;

/** Réponse de connexion avec tokens */
public record LoginResponse(
    String        token,
    String        refreshToken,
    long          expiresIn,       // millisecondes
    UtilisateurDto utilisateur
) {}
