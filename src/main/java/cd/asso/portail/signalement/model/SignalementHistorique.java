package cd.asso.portail.signalement.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "signalement_historique",
        indexes = {@Index(name = "idx_sigh_sig_id", columnList = "signalement_id")})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SignalementHistorique {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "signalement_id", nullable = false)
    private Signalement signalement;
    @Enumerated(EnumType.STRING)
    @Column(name = "ancien_statut", length = 30)
    private Signalement.Statut ancienStatut;
    @Enumerated(EnumType.STRING)
    @Column(name = "nouveau_statut", nullable = false, length = 30)
    private Signalement.Statut nouveauStatut;
    @Column(columnDefinition = "TEXT")
    private String commentaire;
    @Column(name = "modifie_par", length = 100)
    private String modifiePar;
    @CreationTimestamp
    @Column(name = "cree_le", nullable = false, updatable = false)
    private LocalDateTime creeLe;
}
