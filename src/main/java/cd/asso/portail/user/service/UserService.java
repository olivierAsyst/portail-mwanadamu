package cd.asso.portail.user.service;

import cd.asso.portail.user.dto.*;
import cd.asso.portail.user.mapper.UserMapper;
import cd.asso.portail.user.model.Role;
import cd.asso.portail.user.model.Utilisateur;
import cd.asso.portail.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository  repo;
    private final UserMapper      mapper;
    private final PasswordEncoder passwordEncoder;
    private final JavaMailSender  mailSender;

    // ── INSCRIPTION PUBLIQUE ──────────────────────────────────────────

    /**
     * Inscription d'un nouvel utilisateur.
     * Le compte est créé INACTIF (emailVerifie=false) jusqu'à la confirmation email.
     */
    @Transactional
    public UtilisateurDto inscrire(InscriptionRequest req) {
        // Vérifier l'unicité
        if (repo.existsByUsername(req.username())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Le nom d'utilisateur '" + req.username() + "' est déjà utilisé");
        }
        if (repo.existsByEmail(req.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "L'email '" + req.email() + "' est déjà utilisé");
        }

        // Construire l'entité
        Utilisateur user = mapper.fromInscription(req);
        user.setPassword(passwordEncoder.encode(req.password()));
        user.setRole(Role.MEMBRE);
        user.setActif(true);
        user.setEmailVerifie(false);                       // Email non vérifié
        user.setVerificationToken(UUID.randomUUID().toString());

        Utilisateur sauvegarde = repo.save(user);
        log.info("[User] Inscription : {} ({})", sauvegarde.getUsername(), sauvegarde.getEmail());

        // Envoyer l'email de vérification de façon asynchrone
        envoyerEmailVerification(sauvegarde);

        return mapper.toDto(sauvegarde);
    }

    // ── VÉRIFICATION EMAIL ────────────────────────────────────────────

    @Transactional
    public MessageResponse verifierEmail(String token) {
        Utilisateur user = repo.findByVerificationToken(token)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Token de vérification invalide ou expiré"));

        if (user.isEmailVerifie()) {
            return new MessageResponse("Email déjà vérifié");
        }

        repo.validerEmail(user.getId());
        log.info("[User] Email vérifié : {}", user.getEmail());
        return new MessageResponse("Email vérifié avec succès. Vous pouvez maintenant vous connecter.");
    }

    // ── PROFIL PERSONNEL ──────────────────────────────────────────────

    /** Profil de l'utilisateur connecté */
    public ProfilDto monProfil() {
        return mapper.toProfil(utilisateurConnecte());
    }

    /** Mise à jour du profil par l'utilisateur lui-même */
    @Transactional
    public ProfilDto mettreAJourProfil(ProfilUpdateRequest req) {
        Utilisateur user = utilisateurConnecte();
        mapper.updateProfil(req, user);
        return mapper.toProfil(repo.save(user));
    }

    /** Changement de mot de passe par l'utilisateur connecté */
    @Transactional
    public MessageResponse changerPassword(ChangePasswordRequest req) {
        Utilisateur user = utilisateurConnecte();

        if (!passwordEncoder.matches(req.ancienPassword(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "L'ancien mot de passe est incorrect");
        }

        repo.updatePassword(user.getId(), passwordEncoder.encode(req.nouveauPassword()));
        log.info("[User] Mot de passe modifié : {}", user.getUsername());
        return new MessageResponse("Mot de passe modifié avec succès");
    }

    // ── RÉINITIALISATION MOT DE PASSE ─────────────────────────────────

    /** Demande de réinitialisation — envoie un email avec un lien tokenisé */
    @Transactional
    public MessageResponse demanderResetPassword(ResetPasswordDemande req) {
        // On retourne toujours le même message pour ne pas révéler si l'email existe
        repo.findByEmail(req.email()).ifPresent(user -> {
            String token = UUID.randomUUID().toString();
            repo.setResetToken(user.getId(), token, LocalDateTime.now().plusHours(1));
            envoyerEmailReset(user, token);
            log.info("[User] Reset password demandé pour : {}", user.getEmail());
        });

        return new MessageResponse("Si cet email existe, un lien de réinitialisation a été envoyé.");
    }

    /** Confirmation de réinitialisation avec le token reçu par email */
    @Transactional
    public MessageResponse confirmerResetPassword(ResetPasswordConfirmation req) {
        Utilisateur user = repo.findByResetToken(req.token())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Token invalide ou expiré"));

        if (!user.resetTokenEstValide(req.token())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Le lien de réinitialisation a expiré (validité 1h)");
        }

        repo.updatePassword(user.getId(), passwordEncoder.encode(req.nouveauPassword()));

        // Invalider le token et déverrouiller le compte
        user.invaliderResetToken();
        repo.deverrouiller(user.getId());

        log.info("[User] Mot de passe réinitialisé pour : {}", user.getUsername());
        return new MessageResponse("Mot de passe réinitialisé avec succès. Vous pouvez vous connecter.");
    }

    // ── ADMINISTRATION ─────────────────────────────────────────────────

    /** Liste tous les utilisateurs avec filtres optionnels */
    public Page<UtilisateurAdminDto> listerAdmin(
        Boolean actif, Role role, String q, Pageable pageable
    ) {
        if (q != null && !q.isBlank()) {
            return repo.rechercher(q.trim(), pageable).map(mapper::toAdminDto);
        }
        if (role != null) {
            return repo.findByRoleOrderByCreeLe(role, pageable).map(mapper::toAdminDto);
        }
        if (actif != null) {
            return repo.findByActifOrderByCreeLe(actif, pageable).map(mapper::toAdminDto);
        }
        return repo.findAll(pageable).map(mapper::toAdminDto);
    }

    /** Détail d'un utilisateur par ID */
    public UtilisateurAdminDto detailAdmin(Long id) {
        return repo.findById(id)
            .map(mapper::toAdminDto)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Utilisateur #" + id + " introuvable"));
    }

    /** Création d'un utilisateur par l'admin (email validé directement) */
    @Transactional
    public UtilisateurAdminDto creerParAdmin(CreateUserRequest req) {
        if (repo.existsByUsername(req.username())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Username '" + req.username() + "' déjà utilisé");
        }
        if (repo.existsByEmail(req.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Email '" + req.email() + "' déjà utilisé");
        }

        Utilisateur user = mapper.fromCreate(req);
        user.setPassword(passwordEncoder.encode(req.password()));
        user.setEmailVerifie(true);   // L'admin crée un compte directement validé
        user.setActif(true);

        Utilisateur sauvegarde = repo.save(user);
        log.info("[Admin] Utilisateur créé : {} ({})", sauvegarde.getUsername(), sauvegarde.getRole());
        return mapper.toAdminDto(sauvegarde);
    }

    /** Mise à jour partielle par l'admin */
    @Transactional
    public UtilisateurAdminDto mettreAJourAdmin(Long id, UpdateUserRequest req) {
        Utilisateur user = repo.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Utilisateur #" + id + " introuvable"));

        mapper.updateAdmin(req, user);
        Utilisateur sauvegarde = repo.save(user);
        log.info("[Admin] Utilisateur #{} mis à jour", id);
        return mapper.toAdminDto(sauvegarde);
    }

    /** Activer / désactiver un compte */
    @Transactional
    public MessageResponse toggleActif(Long id) {
        Utilisateur user = repo.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Utilisateur #" + id + " introuvable"));

        // Empêcher l'admin de se désactiver lui-même
        String usernameConnecte = SecurityContextHolder.getContext()
            .getAuthentication().getName();
        if (user.getUsername().equals(usernameConnecte)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Impossible de désactiver votre propre compte");
        }

        boolean nouvelEtat = !user.isActif();
        repo.setActif(id, nouvelEtat);
        log.info("[Admin] Compte #{} {} ", id, nouvelEtat ? "activé" : "désactivé");
        return new MessageResponse("Compte " + (nouvelEtat ? "activé" : "désactivé"));
    }

    /** Déverrouiller un compte bloqué */
    @Transactional
    public MessageResponse deverrouiller(Long id) {
        if (!repo.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Utilisateur #" + id + " introuvable");
        }
        repo.deverrouiller(id);
        log.info("[Admin] Compte #{} déverrouillé", id);
        return new MessageResponse("Compte déverrouillé avec succès");
    }

    /** Changer le rôle d'un utilisateur */
    @Transactional
    public MessageResponse changerRole(Long id, Role role) {
        Utilisateur user = repo.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Utilisateur #" + id + " introuvable"));

        String usernameConnecte = SecurityContextHolder.getContext()
            .getAuthentication().getName();
        if (user.getUsername().equals(usernameConnecte)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Impossible de modifier votre propre rôle");
        }

        repo.setRole(id, role);
        log.info("[Admin] Rôle de #{} changé en {}", id, role);
        return new MessageResponse("Rôle mis à jour : " + role.getLibelle());
    }

    /** Supprimer un utilisateur */
    @Transactional
    public void supprimer(Long id) {
        Utilisateur user = repo.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Utilisateur #" + id + " introuvable"));

        String usernameConnecte = SecurityContextHolder.getContext()
            .getAuthentication().getName();
        if (user.getUsername().equals(usernameConnecte)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Impossible de supprimer votre propre compte");
        }

        repo.deleteById(id);
        log.info("[Admin] Utilisateur #{} ({}) supprimé", id, user.getUsername());
    }

    /** Statistiques pour le dashboard */
    public UserStatsDto statistiques() {
        return new UserStatsDto(
            repo.count(),
            repo.countByActif(true),
            repo.countByRole(Role.ADMIN),
            repo.countByRole(Role.MODERATEUR),
            repo.countByRole(Role.MEMBRE),
            repo.countByCompteVerrouille(true)
        );
    }

    // ── Utilitaires ────────────────────────────────────────────────────

    /** Utilisateur actuellement connecté depuis le contexte Spring Security */
    private Utilisateur utilisateurConnecte() {
        String username = SecurityContextHolder.getContext()
            .getAuthentication().getName();
        return repo.findByUsername(username)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                "Session invalide — reconnectez-vous"));
    }

    @Async
    void envoyerEmailVerification(Utilisateur user) {
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setTo(user.getEmail());
            msg.setSubject("[Portail RDC] Vérifiez votre adresse email");
            msg.setText("""
                Bonjour %s,

                Merci de vous être inscrit au Portail Communautaire RDC.
                Cliquez sur le lien ci-dessous pour vérifier votre adresse email :

                https://portail.ton-association.cd/api/auth/verifier-email?token=%s

                Ce lien est valable 24 heures.

                L'équipe du Portail Communautaire
                """.formatted(user.getNomComplet() != null ? user.getNomComplet() : user.getUsername(),
                              user.getVerificationToken()));
            mailSender.send(msg);
        } catch (Exception e) {
            log.warn("[Mail] Impossible d'envoyer l'email de vérification à {} : {}",
                user.getEmail(), e.getMessage());
        }
    }

    @Async
    void envoyerEmailReset(Utilisateur user, String token) {
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setTo(user.getEmail());
            msg.setSubject("[Portail RDC] Réinitialisation de mot de passe");
            msg.setText("""
                Bonjour %s,

                Vous avez demandé une réinitialisation de votre mot de passe.
                Cliquez sur le lien ci-dessous (valable 1 heure) :

                https://portail.ton-association.cd/reinitialiser-mdp?token=%s

                Si vous n'avez pas fait cette demande, ignorez cet email.

                L'équipe du Portail Communautaire
                """.formatted(user.getUsername(), token));
            mailSender.send(msg);
        } catch (Exception e) {
            log.warn("[Mail] Impossible d'envoyer l'email reset à {} : {}",
                user.getEmail(), e.getMessage());
        }
    }

    // Record pour les stats
    public record UserStatsDto(
        long total, long actifs,
        long admins, long moderateurs, long membres,
        long verrouilles
    ) {}
}
