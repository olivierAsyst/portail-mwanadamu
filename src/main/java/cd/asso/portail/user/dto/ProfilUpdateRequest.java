package cd.asso.portail.user.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size; /** Requête de mise à jour du profil (par l'utilisateur lui-même) */
public record ProfilUpdateRequest(

    @Size(max = 100)
    String nomComplet,

    @Pattern(regexp = "^[\\+]?[(]?[0-9]{3}[)]?[-\\s\\.]?[0-9]{3}[-\\s\\.]?[0-9]{4,6}$",
             message = "Numéro invalide")
    String telephone,

    @Size(max = 100)
    String zone
) {}
