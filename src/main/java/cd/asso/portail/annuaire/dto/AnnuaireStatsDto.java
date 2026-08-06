package cd.asso.portail.annuaire.dto;

/** Résumé pour les statistiques du dashboard */
public record AnnuaireStatsDto(
    long enAttente,
    long approuvees,
    long rejetees,
    long archivees,
    long verifiees,
    long total
) {}
