package cd.asso.portail.signalement.repository;

import cd.asso.portail.signalement.model.Signalement;
import cd.asso.portail.signalement.model.Signalement.Statut;
import cd.asso.portail.signalement.model.Signalement.Type;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SignalementRepository extends JpaRepository<Signalement, Long> {
    boolean existsByLocalId(String localId);
    Optional<Signalement> findByLocalId(String localId);

    @Query("SELECT s FROM Signalement s WHERE s.position IS NOT NULL AND s.statut <> 'FERME' ORDER BY s.creeLe DESC")
    List<Signalement> findPourCarte();

    @Query("SELECT s FROM Signalement s WHERE s.position IS NOT NULL AND s.statut = :statut ORDER BY s.creeLe DESC")
    List<Signalement> findPourCarteParStatut(@Param("statut") Statut statut);

    @Query(value = """
        SELECT s.* FROM signalements s
        WHERE s.position IS NOT NULL AND s.statut <> 'FERME'
          AND ST_DWithin(s.position::geography, ST_MakePoint(:lon,:lat)::geography, :rayonMetres)
        ORDER BY ST_Distance(s.position::geography, ST_MakePoint(:lon,:lat)::geography)
    """, nativeQuery = true)
    List<Signalement> findProches(@Param("lat") double lat,
                                  @Param("lon") double lon,
                                  @Param("rayonMetres") double rayonMetres);

    Page<Signalement> findByStatutOrderByCreeLe(Statut statut, Pageable pageable);
    Page<Signalement> findByTypeOrderByCreeLe(Type type, Pageable pageable);
    Page<Signalement> findByZoneOrderByCreeLe(String zone, Pageable pageable);
    Page<Signalement> findByStatutAndTypeOrderByCreeLe(Statut s, Type t, Pageable p);
    Page<Signalement> findByStatutAndZoneOrderByCreeLe(Statut s, String z, Pageable p);
    Page<Signalement> findAllByOrderByCreeLe(Pageable pageable);

    @Modifying
    @Query("""
        UPDATE Signalement s
        SET s.statut    = :statut,
            s.resoluLe  = CASE WHEN :statut = 'RESOLU' THEN CURRENT_TIMESTAMP ELSE s.resoluLe END,
            s.modifieLe = CURRENT_TIMESTAMP
        WHERE s.id = :id
    """)
    void changerStatut(@Param("id") Long id, @Param("statut") Statut statut);

    long countByStatut(Statut statut);
    long countByAnonymeTrue();
    @Query("SELECT COUNT(s) FROM Signalement s WHERE s.position IS NOT NULL")
    long countAvecPosition();
}
