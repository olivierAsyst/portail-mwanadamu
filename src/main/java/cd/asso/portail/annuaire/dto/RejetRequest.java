package cd.asso.portail.annuaire.dto;

import jakarta.validation.constraints.Size; /** Requête de rejet avec motif */
public record RejetRequest(
    @Size(max = 500)
    String motif
) {}
