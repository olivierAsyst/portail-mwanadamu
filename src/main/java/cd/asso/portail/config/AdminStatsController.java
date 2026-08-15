package cd.asso.portail.config;

import cd.asso.portail.annuaire.service.AnnuaireService;
import cd.asso.portail.signalement.service.SignalementService;
import cd.asso.portail.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/stats")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','MODERATEUR')")
@Tag(name = "Dashboard", description = "Stats agrégées pour le tableau de bord Angular")
public class AdminStatsController {
    private final AnnuaireService annuaireService;
    private final SignalementService sigService;
    private final UserService userService;

    @GetMapping
    @Operation(summary = "Stats globales — tous modules en un seul appel")
    public ResponseEntity<AdminStatsResponse> stats() {
        var ann = annuaireService.statistiques();
        var sig = sigService.statistiques();
        var usr = userService.statistiques();
        return ResponseEntity.ok(new AdminStatsResponse(
                ann.enAttente(), ann.approuvees(), ann.total(),
                sig.recu(), sig.enTraitement(), sig.resolu(), sig.total(),
                usr.actifs(), usr.verrouilles(), 0L
        ));
    }

    public record AdminStatsResponse(
            long annuaireEnAttente, long annuaireApprouvees, long annuaireTotal,
            long signalementsRecu, long signalementsEnTraitement, long signalementsResolus, long signalementsTotal,
            long utilisateursActifs, long utilisateursVerrouilles,
            long smsDernieres24h
    ) {
    }
}
