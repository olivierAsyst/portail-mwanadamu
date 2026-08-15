package cd.asso.portail.signalement.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
@Table(name = "signalements", indexes = {
    @Index(name = "idx_sig_type",    columnList = "type"),
    @Index(name = "idx_sig_statut",  columnList = "statut"),
    @Index(name = "idx_sig_zone",    columnList = "zone_id"),
    @Index(name = "idx_sig_cree_le", columnList = "cree_le"),
})
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class Signalement {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Type type;

    @NotBlank @Size(max = 300)
    @Column(nullable = false, length = 300)
    private String titre;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(columnDefinition = "geometry(Point, 4326)")
    private Point position;

    private BigDecimal latitude;
    private BigDecimal longitude;

    @Size(max = 100)
    @Column(name = "zone_id", length = 100)
    private String zone;

    @NotNull @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private Statut statut = Statut.RECU;

    @Builder.Default
    @Column(nullable = false)
    private boolean anonyme = true;

    @Size(max = 100)
    @Column(name = "auteur_ref", length = 100)
    private String auteurRef;

    @Size(max = 36)
    @Column(name = "local_id", length = 36, unique = true)
    private String localId;

    @OneToMany(mappedBy = "signalement", cascade = CascadeType.ALL,
               orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<SignalementPhoto> photos = new ArrayList<>();

    @OneToMany(mappedBy = "signalement", cascade = CascadeType.ALL,
               orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("creeLe ASC")
    @Builder.Default
    private List<SignalementHistorique> historique = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "cree_le", nullable = false, updatable = false)
    private LocalDateTime creeLe;

    @UpdateTimestamp
    @Column(name = "modifie_le", nullable = false)
    private LocalDateTime modifieLe;

    @Column(name = "resolu_le")
    private LocalDateTime resoluLe;

    public enum Type {
        ROUTE, EAU, SECURITE, SANTE, EDUCATION, ENVIRONNEMENT, AUTRE
    }

    public enum Statut {
        RECU, EN_TRAITEMENT, RESOLU, FERME
    }
}
