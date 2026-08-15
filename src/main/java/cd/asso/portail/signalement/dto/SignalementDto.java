package cd.asso.portail.signalement.dto;

import cd.asso.portail.signalement.model.Signalement.Statut;
import cd.asso.portail.signalement.model.Signalement.Type;
import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class SignalementDto {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record SignalementPublicDto(
            Long id,
            Type type,
            String titre,
            String description,
            BigDecimal latitude,
            BigDecimal longitude,
            String zone,
            Statut statut,
            boolean anonyme,
            LocalDateTime creeLe,
            LocalDateTime modifieLe,
            LocalDateTime resoluLe,
            int nombrePhotos
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record SignalementAdminDto(
            Long id,
            Type type,
            String titre,
            String description,
            Double latitude,
            Double longitude,
            String zone,
            Statut statut,
            boolean anonyme,
            String auteurRef,
            String localId,
            LocalDateTime creeLe,
            LocalDateTime modifieLe,
            LocalDateTime resoluLe,
            List<PhotoDto> photos,
            List<HistoriqueDto> historique
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record PhotoDto(
            Long id,
            String cheminFichier,
            Integer tailleKo,
            String nomOriginal
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record HistoriqueDto(
            Long id,
            Statut ancienStatut,
            Statut nouveauStatut,
            String commentaire,
            String modifiePar,
            LocalDateTime creeLe
    ) {
    }

    public record SignalementRequest(
            @NotNull(message = "Le type est obligatoire")
            Type type,
            @NotBlank(message = "Le titre est obligatoire")
            @Size(min = 5, max = 300, message = "Titre entre 5 et 300 caractères")
            String titre,
            @Size(max = 5000)
            String description,
            @DecimalMin("-90.0") @DecimalMax("90.0")
            BigDecimal latitude,
            @DecimalMin("-180.0") @DecimalMax("180.0")
            BigDecimal longitude,
            @Size(max = 100)
            String zone,
            boolean anonyme,
            @Size(max = 36)
            String localId
    ) {
    }

    public record ChangerStatutRequest(
            @NotNull(message = "Le statut est obligatoire")
            Statut nouveauStatut,
            @Size(max = 2000)
            String commentaire
    ) {
    }

    public record SignalementStatsDto(
            long recu,
            long enTraitement,
            long resolu,
            long ferme,
            long total,
            long anonymes,
            long avecPosition
    ) {
    }
}
