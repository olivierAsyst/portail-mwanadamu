package cd.asso.portail.annuaire.dto;

import cd.asso.portail.annuaire.model.AnnuaireEntree;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

/** Requête de création / soumission publique */
public record AnnuaireEntreeRequest(

    @NotBlank(message = "Le nom est obligatoire")
    @Size(min = 2, max = 200, message = "Le nom doit faire entre 2 et 200 caractères")
    String nom,

    @NotNull(message = "La catégorie est obligatoire")
    AnnuaireEntree.Categorie categorie,

    @NotBlank(message = "La zone est obligatoire")
    @Size(max = 100)
    String zone,

    @Size(max = 100)
    String quartier,

    @Size(max = 300)
    String adresse,

    @Pattern(regexp = "^[\\+]?[(]?[0-9]{3}[)]?[-\\s\\.]?[0-9]{3}[-\\s\\.]?[0-9]{4,6}$",
             message = "Numéro de téléphone invalide")
    String telephone,

    @Size(max = 200)
    String horaires,

    @Size(max = 1000)
    String description,

    @DecimalMin(value = "-90.0",  message = "Latitude invalide")
    @DecimalMax(value = "90.0",   message = "Latitude invalide")
    BigDecimal latitude,

    @DecimalMin(value = "-180.0", message = "Longitude invalide")
    @DecimalMax(value = "180.0",  message = "Longitude invalide")
    BigDecimal longitude,

    /** ID local PWA pour la déduplication des soumissions hors-ligne */
    @Size(max = 36)
    String localId
) {}
