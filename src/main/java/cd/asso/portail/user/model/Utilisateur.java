package cd.asso.portail.user.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * Entité Utilisateur — Spring Boot 4.0.5 / Spring Security 7.
 *
 * Implémente UserDetails directement sur l'entité (pattern simplifié).
 * Compatible Jakarta EE 11 / Hibernate ORM 7 / Spring Security 7.
 *
 * Spring Security 7 :
 *  - Plus de méthodes dépréciées à override
 *  - isAccountNonExpired(), isAccountNonLocked(), isCredentialsNonExpired()
 *    ont une implémentation default dans UserDetails → on ne les override
 *    que si on a besoin de logique spécifique
 */
@Entity
@Table(
    name = "utilisateurs",
    indexes = {
        @Index(name = "idx_usr_email",    columnList = "email",    unique = true),
        @Index(name = "idx_usr_username", columnList = "username", unique = true),
        @Index(name = "idx_usr_role",     columnList = "role"),
        @Index(name = "idx_usr_actif",    columnList = "actif"),
        @Index(name = "idx_usr_zone",     columnList = "zone"),
    }
)
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class Utilisateur implements UserDetails {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // ── Identité ──────────────────────────────────────────────────────

    @NotBlank
    @Size(min = 3, max = 50)
    @Pattern(regexp = "^[a-zA-Z0-9._-]+$",
             message = "Le nom d'utilisateur ne peut contenir que des lettres, chiffres, points, tirets et underscores")
    @Column(nullable = false, unique = true, length = 50)
    private String username;

    @NotBlank
    @Email
    @Size(max = 150)
    @Column(nullable = false, unique = true, length = 150)
    private String email;

    /** Hash BCrypt strength=12 — jamais exposé dans les DTOs */
    @NotBlank
    @Column(nullable = false)
    private String password;

    // ── Informations personnelles ─────────────────────────────────────

    @Size(max = 100)
    @Column(name = "nom_complet", length = 100)
    private String nomComplet;

    /** Numéro de téléphone — pour les alertes SMS */
    @Size(max = 20)
    @Column(length = 20)
    private String telephone;

    /** Zone géographique — pour cibler les alertes SMS locales */
    @Size(max = 100)
    @Column(length = 100)
    private String zone;

    // ── Rôle et statut ───────────────────────────────────────────────

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private Role role = Role.MEMBRE;

    /** Compte actif — désactivé = ne peut plus se connecter */
    @Builder.Default
    @Column(nullable = false)
    private boolean actif = true;

    /** Email vérifié — confirmation par lien envoyé à l'inscription */
    @Builder.Default
    @Column(name = "email_verifie", nullable = false)
    private boolean emailVerifie = false;

    // ── Sécurité avancée ─────────────────────────────────────────────

    /** Nombre de tentatives de connexion échouées (anti-brute force) */
    @Builder.Default
    @Column(name = "tentatives_echec", nullable = false)
    private int tentativesEchec = 0;

    /** Compte verrouillé après X échecs consécutifs */
    @Builder.Default
    @Column(name = "compte_verrouille", nullable = false)
    private boolean compteVerrouille = false;

    /** Date de verrouillage — déverrouillage automatique après 30 min */
    @Column(name = "verrouille_le")
    private LocalDateTime verrouilleLE;

    /** Token de réinitialisation de mot de passe (UUID) */
    @Column(name = "reset_token", length = 36)
    private String resetToken;

    /** Expiration du token de réinitialisation (1h) */
    @Column(name = "reset_token_expire")
    private LocalDateTime resetTokenExpire;

    /** Token de vérification email (UUID) */
    @Column(name = "verification_token", length = 36)
    private String verificationToken;

    // ── Traçabilité ───────────────────────────────────────────────────

    @CreationTimestamp
    @Column(name = "cree_le", nullable = false, updatable = false)
    private LocalDateTime creeLe;

    @UpdateTimestamp
    @Column(name = "modifie_le", nullable = false)
    private LocalDateTime modifieLe;

    @Column(name = "derniere_connexion")
    private LocalDateTime derniereConnexion;

    @Column(name = "derniere_connexion_ip", length = 45)
    private String derniereConnexionIp;

    // ── UserDetails — Spring Security 7 ──────────────────────────────

    /**
     * Retourne les autorités Spring Security.
     * Convention Spring Security : préfixe ROLE_ + nom de l'énumération.
     * Ex : Role.ADMIN → "ROLE_ADMIN"
     */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    /**
     * Spring Security 7 : isEnabled() doit refléter si le compte peut
     * s'authentifier. On combine actif + emailVerifie.
     */
    @Override
    public boolean isEnabled() {
        return actif && emailVerifie;
    }

    /**
     * Compte verrouillé après trop de tentatives échouées.
     * Spring Security 7 : implémentation default retourne true,
     * on override pour gérer notre propre logique de verrouillage.
     */
    @Override
    public boolean isAccountNonLocked() {
        if (!compteVerrouille) return true;
        // Déverrouillage automatique après 30 minutes
        if (verrouilleLE != null &&
            verrouilleLE.plusMinutes(30).isBefore(LocalDateTime.now())) {
            return true; // Déverrouillage automatique
        }
        return false;
    }

    // isAccountNonExpired() et isCredentialsNonExpired() :
    // Spring Security 7 — implémentation default retourne true.
    // On ne les override pas : pas de notion d'expiration dans notre modèle.

    // ── Méthodes métier ───────────────────────────────────────────────

    /** Enregistre une connexion réussie — réinitialise le compteur d'échecs */
    public void enregistrerConnexionReussie(String ip) {
        this.tentativesEchec      = 0;
        this.compteVerrouille     = false;
        this.verrouilleLE         = null;
        this.derniereConnexion    = LocalDateTime.now();
        this.derniereConnexionIp  = ip;
    }

    /** Enregistre un échec de connexion — verrouille après 5 échecs */
    public void enregistrerEchecConnexion() {
        this.tentativesEchec++;
        if (this.tentativesEchec >= 5) {
            this.compteVerrouille = true;
            this.verrouilleLE     = LocalDateTime.now();
        }
    }

    /** Vérifie si le token de reset est encore valide */
    public boolean resetTokenEstValide(String token) {
        return token != null
            && token.equals(this.resetToken)
            && this.resetTokenExpire != null
            && this.resetTokenExpire.isAfter(LocalDateTime.now());
    }

    /** Invalide le token de reset après utilisation */
    public void invaliderResetToken() {
        this.resetToken       = null;
        this.resetTokenExpire = null;
    }
}
