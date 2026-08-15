package cd.asso.portail.zone.controller;

import cd.asso.portail.zone.dto.ZoneDto;
import cd.asso.portail.zone.service.ZoneService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/zones")
@RequiredArgsConstructor
@Tag(name = "Zones", description = "Référentiel géographique Est RDC — hiérarchique")
public class ZoneController {

    private final ZoneService service;

    @GetMapping
    @Operation(
            summary     = "Toutes les zones actives — liste plate",
            description = "Utilisé par les selects simples (p-select PrimeNG). " +
                    "Inclut niveau et parentId pour reconstruction côté Angular si besoin."
    )
    public ResponseEntity<List<ZoneDto.ZoneSimpleDto>> listerToutes() {
        return ResponseEntity.ok(service.listerToutes());
    }

    @GetMapping("/niveau/{niveau}")
    @Operation(summary = "Zones d'un niveau (1=Province, 2=Territoire, 3=Groupement)")
    public ResponseEntity<List<ZoneDto.ZoneSimpleDto>> parNiveau(@PathVariable int niveau) {
        return ResponseEntity.ok(service.parNiveau(niveau));
    }

    @GetMapping("/{id}/sous-zones")
    @Operation(summary = "Sous-zones d'une zone parente")
    public ResponseEntity<List<ZoneDto.ZoneSimpleDto>> sousZones(@PathVariable String id) {
        return ResponseEntity.ok(service.sousZones(id));
    }

    @GetMapping("/arbre")
    @Operation(
            summary     = "Arbre hiérarchique complet — pour TreeSelect PrimeNG",
            description = "Format récursif Province → Territoire → Groupement. " +
                    "Mis en cache — à appeler une seule fois au démarrage de la PWA."
    )
    public ResponseEntity<List<ZoneDto.ZoneArbreDto>> arbreComplet() {
        return ResponseEntity.ok(service.arbreComplet());
    }
}
