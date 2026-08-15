package cd.asso.portail.zone.service;

import cd.asso.portail.zone.dto.ZoneDto;
import cd.asso.portail.zone.model.Zone;
import cd.asso.portail.zone.repository.ZoneRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ZoneService {

    private final ZoneRepository repo;
    /**
     * Liste plate de toutes les zones actives.
     * Utilisée par les selects simples (annuaire, signalements).
     * Mise en cache — les zones changent rarement.
     */
    @Cacheable("zones")
    public List<ZoneDto.ZoneSimpleDto> listerToutes() {
        return repo.findByActifTrueOrderByNiveauAscNomAsc()
                .stream()
                .map(z -> new ZoneDto.ZoneSimpleDto(
                        z.getId(), z.getNom(),
                        z.getParent() != null ? z.getParent().getId() : null,
                        z.getNiveau(), z.getLatitude(), z.getLongitude()
                ))
                .toList();
    }

    /**
     * Zones d'un niveau spécifique.
     * Ex : niveau=2 → tous les Territoires et Villes.
     */
    @Cacheable(value = "zones", key = "#niveau")
    public List<ZoneDto.ZoneSimpleDto> parNiveau(int niveau) {
        return repo.findByNiveauAndActifTrueOrderByNomAsc(niveau)
                .stream()
                .map(z -> new ZoneDto.ZoneSimpleDto(
                        z.getId(), z.getNom(),
                        z.getParent() != null ? z.getParent().getId() : null,
                        z.getNiveau(), z.getLatitude(), z.getLongitude()
                ))
                .toList();
    }

    /**
     * Sous-zones d'une zone — ex: sous-zones d'Uvira.
     */
    public List<ZoneDto.ZoneSimpleDto> sousZones(String parentId) {
        return repo.findByParentIdAndActifTrueOrderByNomAsc(parentId)
                .stream()
                .map(z -> new ZoneDto.ZoneSimpleDto(
                        z.getId(), z.getNom(), parentId,
                        z.getNiveau(), z.getLatitude(), z.getLongitude()
                ))
                .toList();
    }

    /**
     * Arbre complet hiérarchique pour PrimeNG TreeSelect Angular.
     * Format récursif : Province → Territoire → Groupement
     */
    @Cacheable(value = "zones", key = "'arbre'")
    public List<ZoneDto.ZoneArbreDto> arbreComplet() {
        return repo.findArbreComplet()
                .stream()
                .map(this::toArbreDto)
                .toList();
    }

    private ZoneDto.ZoneArbreDto toArbreDto(Zone z) {
        return new ZoneDto.ZoneArbreDto(
                z.getId(), z.getNom(), z.getNiveau(),
                z.getLatitude(), z.getLongitude(),
                z.getEnfants().stream()
                        .filter(Zone::isActif)
                        .map(this::toArbreDto)
                        .toList()
        );
    }
}
