package cd.asso.portail.annuaire.dto;

import cd.asso.portail.annuaire.model.AnnuaireEntree;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Requête de mise à jour par l'admin */
public record AnnuaireEntreeUpdateRequest(

    @Size(min = 2, max = 200)
    String nom,

    AnnuaireEntree.Categorie categorie,

    @Size(max = 100)
    String zone,

    @Size(max = 100)
    String quartier,

    @Size(max = 300)
    String adresse,

    String telephone,

    @Size(max = 200)
    String horaires,

    @Size(max = 1000)
    String description,

    BigDecimal latitude,
    BigDecimal longitude
) {}
