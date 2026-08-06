package cd.asso.portail.annuaire.dto;

// ================================================================
// DTOs de l'annuaire — immutables avec Records Java 21
// ================================================================

/** Résultat de la sync delta PWA */
public record SyncResponse(
    java.util.List<AnnuaireEntreeDto> entrees,
    String syncTimestamp,
    int count
) {}
