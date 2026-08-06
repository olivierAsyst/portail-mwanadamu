package cd.asso.portail.user.mapper;

import cd.asso.portail.user.dto.*;
import cd.asso.portail.user.model.Utilisateur;
import org.mapstruct.*;

@Mapper(
    componentModel = "spring",
    unmappedTargetPolicy = ReportingPolicy.WARN,
    nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE
)
public interface UserMapper {

    /** Entity → DTO public */
    UtilisateurDto toDto(Utilisateur u);

    /** Entity → DTO profil personnel */
    ProfilDto toProfil(Utilisateur u);

    /** Entity → DTO admin complet */
    UtilisateurAdminDto toAdminDto(Utilisateur u);

    /**
     * InscriptionRequest → Entity.
     * Le mot de passe est hashé dans le service, pas ici.
     * emailVerifie, actif, role ont des valeurs par défaut dans l'entité.
     */
    @Mapping(target = "id",                  ignore = true)
    @Mapping(target = "password",            ignore = true) // Hashé dans le service
    @Mapping(target = "role",                ignore = true) // Défaut : MEMBRE
    @Mapping(target = "actif",               ignore = true) // Défaut : true
    @Mapping(target = "emailVerifie",        ignore = true) // Défaut : false
    @Mapping(target = "tentativesEchec",     ignore = true)
    @Mapping(target = "compteVerrouille",    ignore = true)
    @Mapping(target = "verrouilleLE",        ignore = true)
    @Mapping(target = "resetToken",          ignore = true)
    @Mapping(target = "resetTokenExpire",    ignore = true)
    @Mapping(target = "verificationToken",   ignore = true)
    @Mapping(target = "creeLe",              ignore = true)
    @Mapping(target = "modifieLe",           ignore = true)
    @Mapping(target = "derniereConnexion",   ignore = true)
    @Mapping(target = "derniereConnexionIp", ignore = true)
    Utilisateur fromInscription(InscriptionRequest req);

    /**
     * CreateUserRequest → Entity (par l'admin).
     */
    @Mapping(target = "id",                  ignore = true)
    @Mapping(target = "password",            ignore = true) // Hashé dans le service
    @Mapping(target = "emailVerifie",        ignore = true) // Admin crée avec email validé
    @Mapping(target = "tentativesEchec",     ignore = true)
    @Mapping(target = "compteVerrouille",    ignore = true)
    @Mapping(target = "verrouilleLE",        ignore = true)
    @Mapping(target = "resetToken",          ignore = true)
    @Mapping(target = "resetTokenExpire",    ignore = true)
    @Mapping(target = "verificationToken",   ignore = true)
    @Mapping(target = "creeLe",              ignore = true)
    @Mapping(target = "modifieLe",           ignore = true)
    @Mapping(target = "derniereConnexion",   ignore = true)
    @Mapping(target = "derniereConnexionIp", ignore = true)
    Utilisateur fromCreate(CreateUserRequest req);

    /**
     * Mise à jour partielle du profil par l'utilisateur.
     * NullValuePropertyMappingStrategy.IGNORE : seuls les champs non-null sont mis à jour.
     */
    @Mapping(target = "id",                  ignore = true)
    @Mapping(target = "username",            ignore = true)
    @Mapping(target = "email",               ignore = true)
    @Mapping(target = "password",            ignore = true)
    @Mapping(target = "role",                ignore = true)
    @Mapping(target = "actif",               ignore = true)
    @Mapping(target = "emailVerifie",        ignore = true)
    @Mapping(target = "tentativesEchec",     ignore = true)
    @Mapping(target = "compteVerrouille",    ignore = true)
    @Mapping(target = "verrouilleLE",        ignore = true)
    @Mapping(target = "resetToken",          ignore = true)
    @Mapping(target = "resetTokenExpire",    ignore = true)
    @Mapping(target = "verificationToken",   ignore = true)
    @Mapping(target = "creeLe",              ignore = true)
    @Mapping(target = "modifieLe",           ignore = true)
    @Mapping(target = "derniereConnexion",   ignore = true)
    @Mapping(target = "derniereConnexionIp", ignore = true)
    void updateProfil(ProfilUpdateRequest req, @MappingTarget Utilisateur u);

    /**
     * Mise à jour par l'admin.
     */
    @Mapping(target = "id",                  ignore = true)
    @Mapping(target = "username",            ignore = true)
    @Mapping(target = "email",               ignore = true)
    @Mapping(target = "password",            ignore = true)
    @Mapping(target = "emailVerifie",        ignore = true)
    @Mapping(target = "tentativesEchec",     ignore = true)
    @Mapping(target = "compteVerrouille",    ignore = true)
    @Mapping(target = "verrouilleLE",        ignore = true)
    @Mapping(target = "resetToken",          ignore = true)
    @Mapping(target = "resetTokenExpire",    ignore = true)
    @Mapping(target = "verificationToken",   ignore = true)
    @Mapping(target = "creeLe",              ignore = true)
    @Mapping(target = "modifieLe",           ignore = true)
    @Mapping(target = "derniereConnexion",   ignore = true)
    @Mapping(target = "derniereConnexionIp", ignore = true)
    void updateAdmin(UpdateUserRequest req, @MappingTarget Utilisateur u);
}
