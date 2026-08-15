package cd.asso.portail.zone.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.locationtech.jts.geom.Point;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "zones", indexes = {
        @Index(name = "idx_zones_parent", columnList = "parent_id"),
        @Index(name = "idx_zones_niveau", columnList = "niveau"),
        @Index(name = "idx_zones_actif",  columnList = "actif"),
})
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class Zone {
    @Id
    @Column(length = 50)
    private String id;              // 'uvira', 'baraka', 'fizi'

    @NotBlank
    @Size(max = 150)
    @Column(nullable = false, length = 150)
    private String nom;

    /**
     * Zone parente — null si niveau 1 (Province).
     * Permet la hiérarchie : Sud-Kivu → Uvira → Kalundu
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private Zone parent;

    /**
     * Sous-zones directes — chargées à la demande.
     */
    @OneToMany(mappedBy = "parent", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Zone> enfants = new ArrayList<>();

    /**
     * Niveau dans la hiérarchie :
     * 1 = Province, 2 = Territoire/Ville,
     * 3 = Groupement, 4 = Village
     */
    @Column(nullable = false)
    @Builder.Default
    private int niveau = 1;

    /**
     * Centre géographique de la zone pour centrer la carte Leaflet
     * automatiquement quand l'utilisateur sélectionne une zone.
     */
    @Column(columnDefinition = "geometry(Point, 4326)")
    private Point position;

    /** Latitude du centre — copie lecture rapide */
    @Column(columnDefinition = "FLOAT", precision = 10, scale = 7)
    private BigDecimal latitude;

    /** Longitude du centre — copie lecture rapide */
    @Column(columnDefinition = "FLOAT", precision = 10, scale = 7)
    private BigDecimal longitude;

    @Builder.Default
    @Column(nullable = false)
    private boolean actif = true;

    @CreationTimestamp
    @Column(name = "cree_le", nullable = false, updatable = false)
    private LocalDateTime creeLe;

    @UpdateTimestamp
    @Column(name = "modifie_le", nullable = false)
    private LocalDateTime modifieLe;
}
