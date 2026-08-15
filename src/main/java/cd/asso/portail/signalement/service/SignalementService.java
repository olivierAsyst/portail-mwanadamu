package cd.asso.portail.signalement.service;

import cd.asso.portail.signalement.dto.SignalementDto.*;
import cd.asso.portail.signalement.mapper.SignalementMapper;
import cd.asso.portail.signalement.model.Signalement;
import cd.asso.portail.signalement.model.Signalement.Statut;
import cd.asso.portail.signalement.model.Signalement.Type;
import cd.asso.portail.signalement.model.SignalementHistorique;
import cd.asso.portail.signalement.repository.SignalementRepository;
import cd.asso.portail.sms.SmsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service @RequiredArgsConstructor @Slf4j
@Transactional(readOnly = true)
public class SignalementService {

    private final SignalementRepository repo;
    private final SignalementMapper     mapper;
    private final SmsService            smsService;

    private static final GeometryFactory GF = new GeometryFactory(new PrecisionModel(), 4326);

    // ── Lecture publique ─────────────────────────────────────────────────

    public List<SignalementPublicDto> pourCarte(Statut statut) {
        List<Signalement> sigs = statut != null
            ? repo.findPourCarteParStatut(statut)
            : repo.findPourCarte();
        return sigs.stream().map(mapper::toPublicDto).toList();
    }

    public List<SignalementPublicDto> parProximite(double lat, double lon, double rayonKm) {
        return repo.findProches(lat, lon, rayonKm * 1000.0)
                   .stream().map(mapper::toPublicDto).toList();
    }

    // ── Soumission publique ──────────────────────────────────────────────

    @Transactional
    public SignalementPublicDto soumettre(SignalementRequest req, String auteurRef) {
        if (req.localId() != null && repo.existsByLocalId(req.localId())) {
            log.info("[Signalement] Doublon localId={}", req.localId());
            return repo.findByLocalId(req.localId()).map(mapper::toPublicDto).orElseThrow();
        }
        Signalement sig = mapper.toEntity(req);
        sig.setStatut(Statut.RECU);
        sig.setLocalId(req.localId());
        if (!req.anonyme() && auteurRef != null) sig.setAuteurRef(auteurRef);
        if (req.latitude() != null && req.longitude() != null) {
            double lon = req.longitude().doubleValue();
            double lat =  req.latitude().doubleValue();
            sig.setPosition(GF.createPoint(new Coordinate(lon, lat)));
            sig.setLatitude(req.latitude()); sig.setLongitude(req.longitude());
        }
        Signalement saved = repo.save(sig);
        log.info("[Signalement] Nouveau #{} — {} ({})", saved.getId(), saved.getTitre(), saved.getType());
        notifierZoneParSms(saved);
        return mapper.toPublicDto(saved);
    }

    // ── Administration ───────────────────────────────────────────────────

    public Page<SignalementAdminDto> listerAdmin(Statut statut, Type type, String zone, Pageable pageable) {
        Page<Signalement> page;
        if (statut != null && type != null)   page = repo.findByStatutAndTypeOrderByCreeLe(statut, type, pageable);
        else if (statut != null && zone != null) page = repo.findByStatutAndZoneOrderByCreeLe(statut, zone, pageable);
        else if (statut != null)              page = repo.findByStatutOrderByCreeLe(statut, pageable);
        else if (type != null)                page = repo.findByTypeOrderByCreeLe(type, pageable);
        else if (zone != null)                page = repo.findByZoneOrderByCreeLe(zone, pageable);
        else                                  page = repo.findAllByOrderByCreeLe(pageable);
        return page.map(mapper::toAdminDto);
    }

    public SignalementAdminDto detailAdmin(Long id) {
        return repo.findById(id).map(mapper::toAdminDto)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Signalement #" + id + " introuvable"));
    }

    // ── Modération ───────────────────────────────────────────────────────

    @Transactional
    public SignalementAdminDto changerStatut(Long id, ChangerStatutRequest req) {
        Signalement sig = repo.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Signalement #" + id + " introuvable"));

        if (sig.getStatut() == req.nouveauStatut())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le statut est déjà " + sig.getStatut());

        String modifiePar = SecurityContextHolder.getContext().getAuthentication().getName();

        SignalementHistorique h = SignalementHistorique.builder()
            .signalement(sig)
            .ancienStatut(sig.getStatut())
            .nouveauStatut(req.nouveauStatut())
            .commentaire(req.commentaire())
            .modifiePar(modifiePar)
            .build();
        sig.getHistorique().add(h);

        repo.changerStatut(id, req.nouveauStatut());
        log.info("[Modération] Signalement #{} : {} → {} par {}", id, sig.getStatut(), req.nouveauStatut(), modifiePar);

        if (req.nouveauStatut() == Statut.RESOLU && sig.getZone() != null)
            notifierResolutionParSms(sig, req.commentaire());

        return detailAdmin(id);
    }

    @Transactional
    public void supprimer(Long id) {
        if (!repo.existsById(id))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Signalement #" + id + " introuvable");
        repo.deleteById(id);
        log.info("[Admin] Signalement #{} supprimé", id);
    }

    // ── Statistiques ─────────────────────────────────────────────────────

    public SignalementStatsDto statistiques() {
        return new SignalementStatsDto(
            repo.countByStatut(Statut.RECU),
            repo.countByStatut(Statut.EN_TRAITEMENT),
            repo.countByStatut(Statut.RESOLU),
            repo.countByStatut(Statut.FERME),
            repo.count(),
            repo.countByAnonymeTrue(),
            repo.countAvecPosition()
        );
    }

    // ── Notifications SMS async ───────────────────────────────────────────

    @Async
    protected void notifierZoneParSms(Signalement sig) {
        if (sig.getType() != Type.SECURITE || sig.getZone() == null) return;
        log.info("[SMS Alerte] Zone {} — Alerte SECURITE : {}", sig.getZone(), sig.getTitre());
    }

    @Async
    protected void notifierResolutionParSms(Signalement sig, String commentaire) {
        String msg = String.format("[Portail RDC] Problème résolu dans %s : %s%s",
            sig.getZone(), sig.getTitre(),
            commentaire != null ? " — " + commentaire : "");
        if (msg.length() > 160) msg = msg.substring(0, 157) + "...";
        log.info("[SMS Résolution] Zone {} — {}", sig.getZone(), msg);
    }
}
