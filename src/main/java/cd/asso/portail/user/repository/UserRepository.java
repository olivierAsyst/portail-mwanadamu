package cd.asso.portail.user.repository;

import cd.asso.portail.user.model.Role;
import cd.asso.portail.user.model.Utilisateur;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<Utilisateur, Long> {

    // ── Recherches par identifiant ────────────────────────────────────

    Optional<Utilisateur> findByUsername(String username);

    Optional<Utilisateur> findByEmail(String email);

    Optional<Utilisateur> findByUsernameOrEmail(String username, String email);

    Optional<Utilisateur> findByResetToken(String resetToken);

    Optional<Utilisateur> findByVerificationToken(String verificationToken);

    // ── Vérifications d'unicité ───────────────────────────────────────

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    // ── Filtres admin ─────────────────────────────────────────────────

    Page<Utilisateur> findByActifOrderByCreeLe(boolean actif, Pageable pageable);

    Page<Utilisateur> findByRoleOrderByCreeLe(Role role, Pageable pageable);

    Page<Utilisateur> findByZoneOrderByUsername(String zone, Pageable pageable);

    @Query("""
        SELECT u FROM Utilisateur u
        WHERE (LOWER(u.username)  LIKE LOWER(CONCAT('%', :q, '%'))
            OR LOWER(u.email)     LIKE LOWER(CONCAT('%', :q, '%'))
            OR LOWER(u.nomComplet) LIKE LOWER(CONCAT('%', :q, '%')))
        ORDER BY u.username ASC
    """)
    Page<Utilisateur> rechercher(@Param("q") String q, Pageable pageable);

    // ── Mises à jour partielles (évite de charger l'entité entière) ───

    @Modifying
    @Query("UPDATE Utilisateur u SET u.actif = :actif WHERE u.id = :id")
    void setActif(@Param("id") Long id, @Param("actif") boolean actif);

    @Modifying
    @Query("UPDATE Utilisateur u SET u.role = :role WHERE u.id = :id")
    void setRole(@Param("id") Long id, @Param("role") Role role);

    @Modifying
    @Query("""
        UPDATE Utilisateur u
        SET u.password = :hash, u.modifieLe = CURRENT_TIMESTAMP
        WHERE u.id = :id
    """)
    void updatePassword(@Param("id") Long id, @Param("hash") String hash);

    @Modifying
    @Query("""
        UPDATE Utilisateur u
        SET u.emailVerifie = TRUE, u.verificationToken = NULL, u.modifieLe = CURRENT_TIMESTAMP
        WHERE u.id = :id
    """)
    void validerEmail(@Param("id") Long id);

    @Modifying
    @Query("""
        UPDATE Utilisateur u
        SET u.compteVerrouille = FALSE,
            u.tentativesEchec = 0,
            u.verrouilleLE = NULL,
            u.modifieLe = CURRENT_TIMESTAMP
        WHERE u.id = :id
    """)
    void deverrouiller(@Param("id") Long id);

    @Modifying
    @Query("""
        UPDATE Utilisateur u
        SET u.resetToken = :token,
            u.resetTokenExpire = :expire,
            u.modifieLe = CURRENT_TIMESTAMP
        WHERE u.id = :id
    """)
    void setResetToken(
        @Param("id") Long id,
        @Param("token") String token,
        @Param("expire") LocalDateTime expire
    );

    @Modifying
    @Query("""
        UPDATE Utilisateur u
        SET u.derniereConnexion = :maintenant,
            u.derniereConnexionIp = :ip,
            u.tentativesEchec = 0,
            u.compteVerrouille = FALSE,
            u.modifieLe = CURRENT_TIMESTAMP
        WHERE u.id = :id
    """)
    void enregistrerConnexion(
        @Param("id") Long id,
        @Param("maintenant") LocalDateTime maintenant,
        @Param("ip") String ip
    );

    @Modifying
    @Query("""
        UPDATE Utilisateur u
        SET u.tentativesEchec = u.tentativesEchec + 1,
            u.compteVerrouille = CASE WHEN u.tentativesEchec >= 4 THEN TRUE ELSE FALSE END,
            u.verrouilleLE = CASE WHEN u.tentativesEchec >= 4 THEN CURRENT_TIMESTAMP ELSE u.verrouilleLE END,
            u.modifieLe = CURRENT_TIMESTAMP
        WHERE u.id = :id
    """)
    void incrementerEchecs(@Param("id") Long id);

    // ── Statistiques ──────────────────────────────────────────────────

    long countByRole(Role role);

    long countByActif(boolean actif);

    long countByCompteVerrouille(boolean compteVerrouille);
}
