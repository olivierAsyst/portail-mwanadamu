package cd.asso.portail.zone.repository;

import cd.asso.portail.zone.model.Zone;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ZoneRepository extends JpaRepository<Zone, String> {
    /** Toutes les zones actives ordonnées par niveau puis nom */
    List<Zone> findByActifTrueOrderByNiveauAscNomAsc();

    /** Zones d'un niveau donné — ex: niveau=2 pour les Territoires */
    List<Zone> findByNiveauAndActifTrueOrderByNomAsc(int niveau);

    /** Sous-zones d'une zone parente */
    List<Zone> findByParentIdAndActifTrueOrderByNomAsc(String parentId);

    /** Zones racines (sans parent = Provinces) */
    List<Zone> findByParentIsNullAndActifTrueOrderByNomAsc();

    /**
     * Arbre complet — utilisé pour construire le sélecteur
     * hiérarchique dans l'Angular PrimeNG TreeSelect.
     */
    @Query("""
        SELECT z FROM Zone z
        LEFT JOIN FETCH z.enfants
        WHERE z.parent IS NULL AND z.actif = TRUE
        ORDER BY z.nom ASC
    """)
    List<Zone> findArbreComplet();
}
