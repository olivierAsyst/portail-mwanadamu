package cd.asso.portail.user.controller;

import cd.asso.portail.user.dto.CreateUserRequest;
import cd.asso.portail.user.dto.MessageResponse;
import cd.asso.portail.user.dto.UpdateUserRequest;
import cd.asso.portail.user.dto.UtilisateurAdminDto;
import cd.asso.portail.user.model.Role;
import cd.asso.portail.user.service.UserService;
import cd.asso.portail.user.service.UserService.UserStatsDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/admin/users")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")                  // Toute la section : ADMIN uniquement
@Tag(name = "Gestion Utilisateurs", description = "CRUD complet — ADMIN uniquement")
public class UserController {

    private final UserService service;

    // ── Liste ─────────────────────────────────────────────────────────

    @Operation(summary = "Lister tous les utilisateurs avec filtres")
    @GetMapping
    public ResponseEntity<Page<UtilisateurAdminDto>> lister(
        @RequestParam(required = false) Boolean actif,
        @RequestParam(required = false) Role    role,
        @RequestParam(required = false) String  q,
        @PageableDefault(size = 20, sort = "username") Pageable pageable
    ) {
        return ResponseEntity.ok(service.listerAdmin(actif, role, q, pageable));
    }

    // ── Détail ────────────────────────────────────────────────────────

    @Operation(summary = "Détail d'un utilisateur par ID")
    @GetMapping("/{id}")
    public ResponseEntity<UtilisateurAdminDto> detail(@PathVariable Long id) {
        return ResponseEntity.ok(service.detailAdmin(id));
    }

    // ── Création ──────────────────────────────────────────────────────

    @Operation(summary = "Créer un utilisateur (email vérifié automatiquement)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UtilisateurAdminDto creer(@Valid @RequestBody CreateUserRequest req) {
        return service.creerParAdmin(req);
    }

    // ── Mise à jour ───────────────────────────────────────────────────

    @Operation(summary = "Mise à jour partielle d'un utilisateur")
    @PatchMapping("/{id}")
    public ResponseEntity<UtilisateurAdminDto> mettreAJour(
        @PathVariable Long id,
        @Valid @RequestBody UpdateUserRequest req
    ) {
        return ResponseEntity.ok(service.mettreAJourAdmin(id, req));
    }

    // ── Activation / Désactivation ────────────────────────────────────

    @Operation(summary = "Activer ou désactiver un compte (toggle)")
    @PatchMapping("/{id}/toggle-actif")
    public ResponseEntity<MessageResponse> toggleActif(@PathVariable Long id) {
        return ResponseEntity.ok(service.toggleActif(id));
    }

    // ── Rôle ──────────────────────────────────────────────────────────

    @Operation(summary = "Changer le rôle d'un utilisateur")
    @PatchMapping("/{id}/role")
    public ResponseEntity<MessageResponse> changerRole(
        @PathVariable Long id,
        @RequestParam Role role
    ) {
        return ResponseEntity.ok(service.changerRole(id, role));
    }

    // ── Déverrouillage ────────────────────────────────────────────────

    @Operation(
        summary     = "Déverrouiller un compte bloqué",
        description = "Réinitialise le compteur d'échecs et supprime le verrouillage."
    )
    @PatchMapping("/{id}/deverrouiller")
    public ResponseEntity<MessageResponse> deverrouiller(@PathVariable Long id) {
        return ResponseEntity.ok(service.deverrouiller(id));
    }

    // ── Suppression ───────────────────────────────────────────────────

    @Operation(summary = "Supprimer définitivement un utilisateur")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable Long id) {
        service.supprimer(id);
    }

    // ── Statistiques ──────────────────────────────────────────────────

    @Operation(summary = "Statistiques utilisateurs pour le dashboard")
    @GetMapping("/stats")
    public ResponseEntity<UserStatsDto> statistiques() {
        return ResponseEntity.ok(service.statistiques());
    }
}
