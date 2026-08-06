package cd.asso.portail.annuaire.dto;

import cd.asso.portail.annuaire.model.AnnuaireEntree;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDateTime; /** Réponse admin — inclut les champs de modération */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AnnuaireEntreeAdminDto(
    Long          id,
    String        slug,
    String        nom,
    AnnuaireEntree.Categorie     categorie,
    String        description,
    String        adresse,
    Double        latitude,
    Double        longitude,
    String        telephone,
    String        horaires,
    String        zone,
    String        quartier,
    AnnuaireEntree.Statut        statut,
    boolean       verifie,
    String        auteurRef,
    String        localId,
    LocalDateTime modifieLe,
    LocalDateTime creeLe,
    LocalDateTime verifeLe
) {}
