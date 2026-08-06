package cd.asso.portail.annuaire.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.locationtech.jts.geom.Point;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Entité principale de l'annuaire participatif local.
 *
 * Exemples : pharmacie, école, source d'eau, ONG, artisan, église, marché.
 * La position GPS est stockée en PostGIS (type Point SRID 4326) pour
 * les requêtes spatiales : ST_DWithin, ST_Distance, ST_Within.
 *
 * Spring Boot 4 / Hibernate ORM 7 / Jakarta EE 11 / PostGIS 2024.1.0
 */
@Entity
@Table(
    name = "annuaire_entrees",
    indexes = {
        @Index(name = "idx_ann_categorie",  columnList = "categorie"),
        @Index(name = "idx_ann_zone",       columnList = "zone_id"),
        @Index(name = "idx_ann_statut",     columnList = "statut"),
        @Index(name = "idx_ann_slug",       columnList = "slug"),
        @Index(name = "idx_ann_verifie",    columnList = "verifie"),
    }
)
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AnnuaireEntree {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Slug URL-safe unique — ex: "pharmacie-du-centre-uvira" */
    @Column(nullable = false, unique = true, length = 200)
    @NotBlank
    private String slug;

    @NotBlank
    @Size(max = 200)
    @Column(nullable = false)
    private String nom;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Categorie categorie;

    @Size(max = 1000)
    @Column(length = 1000)
    private String description;

    @Size(max = 300)
    @Column(length = 300)
    private String adresse;

    /**
     * Coordonnées géospatiales PostGIS.
     * Hibernate ORM 7 avec hibernate-spatial : mapping natif du type Point.
     * Colonne SQL : geometry(Point, 4326) — WGS 84 (GPS standard)
     *
     * Requête spatiale exemple :
     *   SELECT * FROM annuaire_entrees
     *   WHERE ST_DWithin(position::geography,
     *                    ST_MakePoint(:lon, :lat)::geography, :rayonMetres)
     */
    @Column(columnDefinition = "geometry(Point, 4326)")
    private Point position;

    /** Latitude — copie lecture directe sans désérialisation PostGIS */
    private BigDecimal latitude;

    /** Longitude — copie lecture directe */
    private BigDecimal longitude;

    @Size(max = 20)
    @Column(length = 20)
    private String telephone;

    @Size(max = 200)
    @Column(length = 200)
    private String horaires;

    /** Zone géographique : uvira, baraka, bukavu, fizi… */
    @Size(max = 100)
    @Column(name = "zone_id", length = 100)
    private String zone;

    @Size(max = 100)
    @Column(length = 100)
    private String quartier;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private Statut statut = Statut.EN_ATTENTE;

    /** Vérifié physiquement sur le terrain par un bénévole */
    @Builder.Default
    private boolean verifie = false;

    /** Référence opaque de l'auteur — identité non exposée publiquement */
    @Size(max = 100)
    @Column(name = "auteur_ref", length = 100)
    private String auteurRef;

    /** ID local PWA pour la déduplication des soumissions hors-ligne */
    @Column(name = "local_id", length = 36, unique = true)
    private String localId;

    @CreationTimestamp
    @Column(name = "cree_le", nullable = false, updatable = false)
    private LocalDateTime creeLe;

    @UpdateTimestamp
    @Column(name = "modifie_le", nullable = false)
    private LocalDateTime modifieLe;

    @Column(name = "verifie_le")
    private LocalDateTime verifeLe;

    // ── Énumérations ─────────────────────────────────────────

    public enum Categorie {
        SANTE,          // Hôpital, dispensaire, pharmacie
        EDUCATION,      // École, université, bibliothèque
        EAU,            // Source, pompe, puits, château d'eau
        ALIMENTATION,   // Marché, boulangerie, moulin
        COMMERCE,       // Boutique, atelier, artisan
        TRANSPORT,      // Arrêt bus, gare, port
        ADMINISTRATION, // Mairie, bureau ONG, commissariat
        CULTE,          // Église, mosquée, temple
        JEUNESSE,       // Centre jeunes, terrain de sport
        SECURITE,       // Poste de police, point de signalement
        AUTRE
    }

    public enum Statut {
        EN_ATTENTE,   // Soumis, pas encore modéré
        APPROUVE,     // Visible dans l'annuaire public
        REJETE,       // Refusé par le modérateur
        ARCHIVE       // Plus actif mais conservé
    }
}
