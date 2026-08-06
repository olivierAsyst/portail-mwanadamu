package cd.asso.portail.annuaire.repository;

import cd.asso.portail.annuaire.model.AnnuaireEntree;
import cd.asso.portail.annuaire.model.AnnuaireEntree.Categorie;
import cd.asso.portail.annuaire.model.AnnuaireEntree.Statut;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface AnnuaireRepository extends JpaRepository<AnnuaireEntree, Long> {

    // ── Recherches standard ───────────────────────────────────────────

    Optional<AnnuaireEntree> findBySlug(String slug);

    Optional<AnnuaireEntree> findByLocalId(String localId);

    boolean existsBySlug(String slug);

    boolean existsByLocalId(String localId);

    // ── Filtres publics (statut = APPROUVE) ───────────────────────────

    Page<AnnuaireEntree> findByStatutOrderByNomAsc(Statut statut, Pageable pageable);

    Page<AnnuaireEntree> findByStatutAndCategorieOrderByNomAsc(
        Statut statut, Categorie categorie, Pageable pageable);

    Page<AnnuaireEntree> findByStatutAndZoneOrderByNomAsc(
        Statut statut, String zone, Pageable pageable);

    Page<AnnuaireEntree> findByStatutAndCategorieAndZoneOrderByNomAsc(
        Statut statut, Categorie categorie, String zone, Pageable pageable);

    // ── Recherche texte (insensible à la casse) ───────────────────────

    @Query("""
        SELECT e FROM AnnuaireEntree e
        WHERE e.statut = :statut
          AND (LOWER(e.nom)         LIKE LOWER(CONCAT('%', :q, '%'))
            OR LOWER(e.description) LIKE LOWER(CONCAT('%', :q, '%'))
            OR LOWER(e.adresse)     LIKE LOWER(CONCAT('%', :q, '%')))
        ORDER BY e.nom ASC
    """)
    Page<AnnuaireEntree> rechercherParTexte(
        @Param("statut") Statut statut,
        @Param("q") String q,
        Pageable pageable
    );

    // ── Requêtes spatiales PostGIS ────────────────────────────────────

    /**
     * Entrées dans un rayon donné (en km) autour d'un point GPS.
     *
     * ST_DWithin avec ::geography convertit les coordonnées en mètres sphériques.
     * Paramètre rayonMetres = rayonKm * 1000
     */
    @Query(value = """
        SELECT e.*
        FROM annuaire_entrees e
        WHERE e.statut = 'APPROUVE'
          AND e.position IS NOT NULL
          AND ST_DWithin(
              e.position::geography,
              ST_MakePoint(:lon, :lat)::geography,
              :rayonMetres
          )
        ORDER BY ST_Distance(
            e.position::geography,
            ST_MakePoint(:lon, :lat)::geography
        ) ASC
    """, nativeQuery = true)
    List<AnnuaireEntree> trouverProches(
        @Param("lat") double lat,
        @Param("lon") double lon,
        @Param("rayonMetres") double rayonMetres
    );

    /**
     * Entrées modifiées après un timestamp — utilisé pour la sync delta PWA.
     * La PWA envoie son dernier timestamp, reçoit uniquement le diff.
     */
    List<AnnuaireEntree> findByStatutAndModifieLeAfterOrderByModifieLeAsc(
        Statut statut, LocalDateTime depuis
    );

    /** Toutes les entrées approuvées (pour sync initiale sans timestamp) */
    List<AnnuaireEntree> findByStatutOrderByModifieLeAsc(Statut statut);

    // ── Modération ────────────────────────────────────────────────────

    /** File de modération — entrées en attente, les plus anciennes d'abord */
    Page<AnnuaireEntree> findByStatutOrderByCreeLe(Statut statut, Pageable pageable);

    /** Comptage pour le dashboard admin */
    long countByStatut(Statut statut);

    long countByVerifie(boolean verifie);

    // ── Mises à jour partielles ───────────────────────────────────────

    @Modifying
    @Query("UPDATE AnnuaireEntree e SET e.statut = :statut, e.modifieLe = CURRENT_TIMESTAMP WHERE e.id = :id")
    void changerStatut(@Param("id") Long id, @Param("statut") Statut statut);

    @Modifying
    @Query("""
        UPDATE AnnuaireEntree e
        SET e.verifie = true, e.verifeLe = :maintenant, e.modifieLe = CURRENT_TIMESTAMP
        WHERE e.id = :id
    """)
    void marquerVerifie(@Param("id") Long id, @Param("maintenant") LocalDateTime maintenant);
}
