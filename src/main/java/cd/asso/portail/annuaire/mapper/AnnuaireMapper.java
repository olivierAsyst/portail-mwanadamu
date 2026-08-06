package cd.asso.portail.annuaire.mapper;

import cd.asso.portail.annuaire.dto.AnnuaireEntreeAdminDto;
import cd.asso.portail.annuaire.dto.AnnuaireEntreeDto;
import cd.asso.portail.annuaire.dto.AnnuaireEntreeRequest;
import cd.asso.portail.annuaire.dto.AnnuaireEntreeUpdateRequest;
import cd.asso.portail.annuaire.model.AnnuaireEntree;
import org.mapstruct.*;

/**
 * Mapper MapStruct — conversion DTO ↔ Entity.
 * Généré automatiquement à la compilation, zéro reflection.
 * Spring Boot 4 / MapStruct 1.6.x / Records Java 21
 */
@Mapper(
    componentModel = "spring",
    unmappedTargetPolicy = ReportingPolicy.WARN,
    nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE
)
public interface AnnuaireMapper {

    /** Entity → DTO public (exclut auteurRef, localId) */
    AnnuaireEntreeDto toDto(AnnuaireEntree entree);

    /** Entity → DTO admin (tous les champs) */
    AnnuaireEntreeAdminDto toAdminDto(AnnuaireEntree entree);

    /**
     * Request → Entity (création).
     * Le slug, statut et localId sont gérés dans le service.
     */
    @Mapping(target = "id",        ignore = true)
    @Mapping(target = "slug",      ignore = true)
    @Mapping(target = "statut",    ignore = true)
    @Mapping(target = "verifie",   ignore = true)
    @Mapping(target = "auteurRef", ignore = true)
    @Mapping(target = "position",  ignore = true)  // Géré séparément (PostGIS)
    @Mapping(target = "creeLe",    ignore = true)
    @Mapping(target = "modifieLe", ignore = true)
    @Mapping(target = "verifeLe",  ignore = true)
    AnnuaireEntree toEntity(AnnuaireEntreeRequest request);

    /**
     * UpdateRequest → Entity (mise à jour partielle).
     * Seuls les champs non-null de la request sont appliqués.
     * NullValuePropertyMappingStrategy.IGNORE garantit la mise à jour partielle.
     */
    @Mapping(target = "id",        ignore = true)
    @Mapping(target = "slug",      ignore = true)
    @Mapping(target = "statut",    ignore = true)
    @Mapping(target = "verifie",   ignore = true)
    @Mapping(target = "auteurRef", ignore = true)
    @Mapping(target = "localId",   ignore = true)
    @Mapping(target = "position",  ignore = true)
    @Mapping(target = "creeLe",    ignore = true)
    @Mapping(target = "modifieLe", ignore = true)
    @Mapping(target = "verifeLe",  ignore = true)
    void updateEntity(AnnuaireEntreeUpdateRequest request, @MappingTarget AnnuaireEntree entree);
}
