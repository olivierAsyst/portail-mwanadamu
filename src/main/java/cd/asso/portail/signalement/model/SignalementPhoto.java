package cd.asso.portail.signalement.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "signalement_photos")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SignalementPhoto {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "signalement_id", nullable = false)
    private Signalement signalement;
    @Column(name = "chemin_fichier", nullable = false, length = 500)
    private String cheminFichier;
    @Column(name = "taille_ko")
    private Integer tailleKo;
    @Column(name = "nom_original", length = 255)
    private String nomOriginal;
    @CreationTimestamp
    @Column(name = "cree_le", nullable = false, updatable = false)
    private LocalDateTime creeLe;
}
