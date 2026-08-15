package cd.asso.portail.signalement.controller;

import cd.asso.portail.signalement.dto.SignalementDto.*;
import cd.asso.portail.signalement.model.Signalement.Statut;
import cd.asso.portail.signalement.model.Signalement.Type;
import cd.asso.portail.signalement.service.SignalementService;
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
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/signalements")
@RequiredArgsConstructor
@Tag(name = "Signalements", description = "Signalements citoyens — soumission, carte, modération")
public class SignalementController {

    private final SignalementService service;

    // ── Publics ──────────────────────────────────────────────────────────

    @GetMapping("/carte")
    @Operation(summary = "Signalements pour la carte Leaflet publique")
    public ResponseEntity<List<SignalementPublicDto>> pourCarte(
            @RequestParam(required = false) Statut statut) {
        return ResponseEntity.ok(service.pourCarte(statut));
    }

    @GetMapping("/proximite")
    @Operation(summary = "Signalements dans un rayon GPS (km)")
    public ResponseEntity<List<SignalementPublicDto>> parProximite(
            @RequestParam double lat, @RequestParam double lon,
            @RequestParam(defaultValue = "10") double rayon) {
        return ResponseEntity.ok(service.parProximite(lat, lon, rayon));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Soumettre un signalement — anonyme ou authentifié")
    public SignalementPublicDto soumettre(
            @Valid @RequestBody SignalementRequest req,
            @AuthenticationPrincipal UserDetails principal) {
        String auteurRef = (principal != null && !req.anonyme()) ? principal.getUsername() : null;
        return service.soumettre(req, auteurRef);
    }

    // ── Admin ────────────────────────────────────────────────────────────

    @GetMapping("/admin")
    @PreAuthorize("hasAnyRole('ADMIN','MODERATEUR')")
    @Operation(summary = "Liste admin paginée avec filtres")
    public ResponseEntity<Page<SignalementAdminDto>> listerAdmin(
            @RequestParam(required = false) Statut statut,
            @RequestParam(required = false) Type type,
            @RequestParam(required = false) String zone,
            @PageableDefault(size = 20, sort = "creeLe") Pageable pageable) {
        return ResponseEntity.ok(service.listerAdmin(statut, type, zone, pageable));
    }

    @GetMapping("/admin/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','MODERATEUR')")
    @Operation(summary = "Détail admin complet avec photos et historique")
    public ResponseEntity<SignalementAdminDto> detailAdmin(@PathVariable Long id) {
        return ResponseEntity.ok(service.detailAdmin(id));
    }

    @PatchMapping("/{id}/statut")
    @PreAuthorize("hasAnyRole('ADMIN','MODERATEUR')")
    @Operation(summary = "Changer le statut — enregistre l'historique automatiquement")
    public ResponseEntity<SignalementAdminDto> changerStatut(
            @PathVariable Long id,
            @Valid @RequestBody ChangerStatutRequest req) {
        return ResponseEntity.ok(service.changerStatut(id, req));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Supprimer définitivement — ADMIN uniquement")
    public void supprimer(@PathVariable Long id) {
        service.supprimer(id);
    }

    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('ADMIN','MODERATEUR')")
    @Operation(summary = "Statistiques des signalements")
    public ResponseEntity<SignalementStatsDto> statistiques() {
        return ResponseEntity.ok(service.statistiques());
    }
}
