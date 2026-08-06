package cd.asso.portail.user.controller;

import cd.asso.portail.user.dto.*;
import cd.asso.portail.user.model.Role;
import cd.asso.portail.user.model.Utilisateur;
import cd.asso.portail.user.repository.UserRepository;
import cd.asso.portail.user.service.AuthService;
import cd.asso.portail.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@Tag(name = "Authentification", description = "Inscription, connexion, profil, reset password")
public class AuthController {

    private final AuthService authService;
    private final UserService userService;
    private final UserRepository userRepo;
    private final PasswordEncoder passwordEncoder;

    // ── Connexion ─────────────────────────────────────────────────────

    @Operation(summary = "Connexion — retourne access + refresh tokens JWT")
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(
        @Valid @RequestBody LoginRequest req,
        HttpServletRequest httpReq
    ) {
        if (userRepo.findAll().isEmpty()) {
            Utilisateur admin = new Utilisateur();
            admin.setUsername("admin");
            admin.setEmail("admin@ton-association.cd");
            admin.setPassword(passwordEncoder.encode("Admin1234!"));
            admin.setEmailVerifie(true);
            admin.setRole(Role.ADMIN);
            userRepo.save(admin);
        }
        return ResponseEntity.ok(authService.login(req, httpReq));
    }

    // ── Rafraîchissement ─────────────────────────────────────────────

    @Operation(summary = "Nouveau access token depuis un refresh token valide")
    @PostMapping("/refresh")
    public ResponseEntity<LoginResponse> refresh(
        @RequestHeader("X-Refresh-Token") String refreshToken
    ) {
        return ResponseEntity.ok(authService.rafraichir(refreshToken));
    }

    // ── Inscription ───────────────────────────────────────────────────

    @Operation(
        summary     = "Inscription d'un nouveau membre",
        description = "Crée un compte en attente de vérification email."
    )
    @PostMapping("/inscription")
    @ResponseStatus(HttpStatus.CREATED)
    public UtilisateurDto inscrire(@Valid @RequestBody InscriptionRequest req) {
        return userService.inscrire(req);
    }

    // ── Vérification email ────────────────────────────────────────────

    @Operation(summary = "Vérifier l'email via le token reçu par mail")
    @GetMapping("/verifier-email")
    public ResponseEntity<MessageResponse> verifierEmail(@RequestParam String token) {
        return ResponseEntity.ok(userService.verifierEmail(token));
    }

    // ── Profil connecté ───────────────────────────────────────────────

    @Operation(summary = "Profil de l'utilisateur connecté (nécessite token JWT)")
    @GetMapping("/me")
    public ResponseEntity<UtilisateurDto> me(
        @AuthenticationPrincipal UserDetails principal
    ) {
        return ResponseEntity.ok(authService.me(principal.getUsername()));
    }

    @Operation(summary = "Mettre à jour son profil personnel")
    @PatchMapping("/me")
    public ResponseEntity<ProfilDto> mettreAJourProfil(
        @Valid @RequestBody ProfilUpdateRequest req
    ) {
        return ResponseEntity.ok(userService.mettreAJourProfil(req));
    }

    @Operation(summary = "Changer son mot de passe")
    @PostMapping("/me/changer-password")
    public ResponseEntity<MessageResponse> changerPassword(
        @Valid @RequestBody ChangePasswordRequest req
    ) {
        return ResponseEntity.ok(userService.changerPassword(req));
    }

    // ── Reset mot de passe ────────────────────────────────────────────

    @Operation(summary = "Demander un lien de réinitialisation de mot de passe")
    @PostMapping("/reset-password")
    public ResponseEntity<MessageResponse> demanderReset(
        @Valid @RequestBody ResetPasswordDemande req
    ) {
        return ResponseEntity.ok(userService.demanderResetPassword(req));
    }

    @Operation(summary = "Confirmer la réinitialisation avec le token reçu par email")
    @PostMapping("/reset-password/confirmer")
    public ResponseEntity<MessageResponse> confirmerReset(
        @Valid @RequestBody ResetPasswordConfirmation req
    ) {
        return ResponseEntity.ok(userService.confirmerResetPassword(req));
    }
}
