package cd.asso.portail.zone.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.util.List;

public class ZoneDto {

    /** DTO plat — pour les selects simples (p-select PrimeNG) */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ZoneSimpleDto(
            String id,
            String nom,
            String parentId,
            int    niveau,
            BigDecimal latitude,
            BigDecimal longitude
    ) {}

    /**
     * DTO arbre — pour le TreeSelect PrimeNG.
     * Chaque zone contient ses enfants récursivement.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ZoneArbreDto(
            String          id,
            String          nom,
            int             niveau,
            BigDecimal      latitude,
            BigDecimal      longitude,
            List<ZoneArbreDto> enfants
    ) {}
}
