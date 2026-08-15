package cd.asso.portail.signalement.mapper;

import cd.asso.portail.signalement.dto.SignalementDto.*;
import cd.asso.portail.signalement.model.Signalement;
import cd.asso.portail.signalement.model.SignalementHistorique;
import cd.asso.portail.signalement.model.SignalementPhoto;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring",
        unmappedTargetPolicy = ReportingPolicy.WARN,
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface SignalementMapper {

    @Mapping(target = "nombrePhotos", expression = "java(s.getPhotos().size())")
    SignalementPublicDto toPublicDto(Signalement s);

    SignalementAdminDto toAdminDto(Signalement s);

    PhotoDto toPhotoDto(SignalementPhoto p);

    HistoriqueDto toHistoriqueDto(SignalementHistorique h);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "statut", ignore = true)
    @Mapping(target = "auteurRef", ignore = true)
    @Mapping(target = "position", ignore = true)
    @Mapping(target = "photos", ignore = true)
    @Mapping(target = "historique", ignore = true)
    @Mapping(target = "creeLe", ignore = true)
    @Mapping(target = "modifieLe", ignore = true)
    @Mapping(target = "resoluLe", ignore = true)
    Signalement toEntity(SignalementRequest req);
}
