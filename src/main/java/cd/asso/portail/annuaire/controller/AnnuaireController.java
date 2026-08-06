package cd.asso.portail.annuaire.controller;

import cd.asso.portail.annuaire.dto.*;
import cd.asso.portail.annuaire.model.AnnuaireEntree.Categorie;
import cd.asso.portail.annuaire.model.AnnuaireEntree.Statut;
import cd.asso.portail.annuaire.service.AnnuaireService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/annuaire")
@RequiredArgsConstructor
@Tag(name = "Annuaire", description = "CRUD et modération de l'annuaire local participatif")
public class AnnuaireController {

    private final AnnuaireService service;

    // ═══════════════════════════════════════════════════════════════
    //  ENDPOINTS PUBLICS — accessibles sans authentification
    //  (PWA hors-ligne, citoyens anonymes)
    // ═══════════════════════════════════════════════════════════════

    @Operation(
        summary = "Lister les entrées approuvées",
        description = "Retourne une page d'entrées filtrables par catégorie, zone et texte libre."
    )
    @GetMapping
    public ResponseEntity<Page<AnnuaireEntreeDto>> lister(
        @RequestParam(required = false) Categorie categorie,
        @RequestParam(required = false) String    zone,
        @RequestParam(required = false) String    q,
        @PageableDefault(size = 20, sort = "nom") Pageable pageable
    ) {
        return ResponseEntity.ok(service.lister(categorie, zone, q, pageable));
    }

    @Operation(summary = "Entrées proches d'une position GPS")
    @GetMapping("/proximite")
    public ResponseEntity<List<AnnuaireEntreeDto>> parProximite(
        @RequestParam double lat,
        @RequestParam double lon,
        @RequestParam(defaultValue = "10") double rayon
    ) {
        return ResponseEntity.ok(service.parProximite(lat, lon, rayon));
    }

    @Operation(
        summary     = "Synchronisation delta pour la PWA hors-ligne",
        description = """
            Retourne uniquement les entrées modifiées APRÈS le timestamp `depuis`.
            La PWA Angular stocke ce timestamp dans IndexedDB et l'envoie à chaque ouverture.
            Cela évite de retélécharger tout l'annuaire à chaque sync.

            Header de réponse X-Sync-Timestamp : stocker pour le prochain appel.
            Header X-Delta-Count : nombre d'entrées retournées.
        """
    )
    @GetMapping("/sync")
    public ResponseEntity<List<AnnuaireEntreeDto>> sync(
        @Parameter(description = "ISO-8601 : 2024-03-15T10:30:00Z. Null = sync initiale complète.")
        @RequestParam(required = false) LocalDateTime depuis
    ) {
        SyncResponse result = service.synchroniser(depuis);

        return ResponseEntity.ok()
            .header("X-Sync-Timestamp", result.syncTimestamp())
            .header("X-Delta-Count",    String.valueOf(result.count()))
            .header(HttpHeaders.CACHE_CONTROL, "public, max-age=300") // Cache 5 min
            .body(result.entrees());
    }

    @Operation(summary = "Détail d'une entrée par son slug")
    @GetMapping("/{slug}")
    public ResponseEntity<AnnuaireEntreeDto> detail(@PathVariable String slug) {
        return ResponseEntity.ok(service.parSlug(slug));
    }

    @Operation(
        summary     = "Exporter l'annuaire en PDF",
        description = "PDF imprimable pour affichage physique dans les villages et centres communautaires."
    )
    @GetMapping("/export/pdf")
    public ResponseEntity<byte[]> exporterPdf(
        @RequestParam(required = false) String zone
    ) {
        byte[] pdf  = service.exporterPdf(zone);
        String nom  = "annuaire" + (zone != null ? "-" + zone : "") + ".pdf";

        return ResponseEntity.ok()
            .contentType(MediaType.APPLICATION_PDF)
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + nom + "\"")
            .body(pdf);
    }

    // ═══════════════════════════════════════════════════════════════
    //  SOUMISSION PUBLIQUE — citoyen authentifié ou anonyme
    // ═══════════════════════════════════════════════════════════════

    @Operation(
        summary     = "Soumettre une nouvelle entrée",
        description = "Statut initial : EN_ATTENTE. Nécessite validation par un modérateur."
    )
    @ApiResponse(responseCode = "201", description = "Entrée soumise avec succès")
    @ApiResponse(responseCode = "400", description = "Données invalides")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AnnuaireEntreeDto soumettre(
        @Valid @RequestBody AnnuaireEntreeRequest request,
        @AuthenticationPrincipal UserDetails       principal
    ) {
        String auteurRef = principal != null ? principal.getUsername() : null;
        return service.soumettre(request, auteurRef);
    }

    // ═══════════════════════════════════════════════════════════════
    //  ADMINISTRATION — CRUD complet (ADMIN uniquement)
    // ═══════════════════════════════════════════════════════════════

    @Operation(summary = "Liste admin avec filtre statut")
    @GetMapping("/admin")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATEUR')")
    public ResponseEntity<Page<AnnuaireEntreeAdminDto>> listerAdmin(
        @RequestParam(required = false) Statut statut,
        @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(service.listerAdmin(statut, pageable));
    }

    @Operation(summary = "Détail admin complet d'une entrée")
    @GetMapping("/admin/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATEUR')")
    public ResponseEntity<AnnuaireEntreeAdminDto> detailAdmin(@PathVariable Long id) {
        return ResponseEntity.ok(service.detailAdmin(id));
    }

    @Operation(summary = "Mettre à jour une entrée (mise à jour partielle)")
    @PatchMapping("/admin/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AnnuaireEntreeAdminDto> mettreAJour(
        @PathVariable Long id,
        @Valid @RequestBody AnnuaireEntreeUpdateRequest request
    ) {
        return ResponseEntity.ok(service.mettreAJour(id, request));
    }

    @Operation(summary = "Supprimer définitivement une entrée")
    @DeleteMapping("/admin/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable Long id) {
        service.supprimer(id);
    }

    // ═══════════════════════════════════════════════════════════════
    //  MODÉRATION — MODERATEUR ou ADMIN
    // ═══════════════════════════════════════════════════════════════

    @Operation(summary = "File de modération — entrées EN_ATTENTE")
    @GetMapping("/moderation")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATEUR')")
    public ResponseEntity<Page<AnnuaireEntreeAdminDto>> fileModeration(
        @PageableDefault(size = 15, sort = "creeLe") Pageable pageable
    ) {
        return ResponseEntity.ok(service.fileModeration(pageable));
    }

    @Operation(summary = "Approuver une entrée — rend visible dans l'annuaire public")
    @PatchMapping("/{id}/approuver")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATEUR')")
    public ResponseEntity<AnnuaireEntreeAdminDto> approuver(@PathVariable Long id) {
        return ResponseEntity.ok(service.approuver(id));
    }

    @Operation(summary = "Rejeter une entrée avec motif optionnel")
    @PatchMapping("/{id}/rejeter")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATEUR')")
    public ResponseEntity<AnnuaireEntreeAdminDto> rejeter(
        @PathVariable Long id,
        @Valid @RequestBody(required = false) RejetRequest request
    ) {
        return ResponseEntity.ok(service.rejeter(id, request != null ? request.motif() : null));
    }

    @Operation(summary = "Archiver une entrée obsolète")
    @PatchMapping("/{id}/archiver")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATEUR')")
    public ResponseEntity<AnnuaireEntreeAdminDto> archiver(@PathVariable Long id) {
        return ResponseEntity.ok(service.archiver(id));
    }

    @Operation(
        summary     = "Marquer une entrée comme vérifiée sur le terrain",
        description = "Un bénévole a physiquement vérifié que l'entrée est exacte et à jour."
    )
    @PatchMapping("/{id}/verifier")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATEUR')")
    public ResponseEntity<AnnuaireEntreeAdminDto> marquerVerifie(@PathVariable Long id) {
        return ResponseEntity.ok(service.marquerVerifie(id));
    }

    // ═══════════════════════════════════════════════════════════════
    //  STATISTIQUES
    // ═══════════════════════════════════════════════════════════════

    @Operation(summary = "Statistiques de l'annuaire pour le dashboard admin")
    @GetMapping("/admin/stats")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATEUR')")
    public ResponseEntity<AnnuaireStatsDto> statistiques() {
        return ResponseEntity.ok(service.statistiques());
    }
}
