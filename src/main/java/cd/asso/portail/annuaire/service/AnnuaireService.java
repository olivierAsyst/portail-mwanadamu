package cd.asso.portail.annuaire.service;

import cd.asso.portail.annuaire.dto.*;
import cd.asso.portail.annuaire.mapper.AnnuaireMapper;
import cd.asso.portail.annuaire.model.AnnuaireEntree;
import cd.asso.portail.annuaire.model.AnnuaireEntree.Categorie;
import cd.asso.portail.annuaire.model.AnnuaireEntree.Statut;
import cd.asso.portail.annuaire.repository.AnnuaireRepository;
import cd.asso.portail.user.model.Role;
import cd.asso.portail.user.model.Utilisateur;
import cd.asso.portail.user.repository.UserRepository;
import com.github.slugify.Slugify;
import com.itextpdf.kernel.colors.ColorConstants;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.element.Cell;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class AnnuaireService {

    private final AnnuaireRepository repo;
    private final AnnuaireMapper     mapper;
    private final AnnuaireNotificationService notifService;

    // SRID 4326 = WGS 84 (coordonnées GPS standard)
    private static final GeometryFactory GF =
        new GeometryFactory(new PrecisionModel(), 4326);

    private static final Slugify SLUGIFY = Slugify.builder()
        .lowerCase(true)
        .transliterator(true)
        .build();

    @Value("${app.annuaire.default-radius-km:10}")
    private double defaultRadiusKm;

    // ── LECTURE PUBLIQUE ──────────────────────────────────────────────

    /**
     * Liste paginée des entrées approuvées avec filtres optionnels.
     * Mis en cache 10 min — économise la base de données.
     */
    @Cacheable(value = "annuaire", key = "#categorie + '_' + #zone + '_' + #q + '_' + #pageable.pageNumber")
    public Page<AnnuaireEntreeDto> lister(
        Categorie categorie, String zone, String q, Pageable pageable
    ) {
        Page<AnnuaireEntree> page;

        if (q != null && !q.isBlank()) {
            page = repo.rechercherParTexte(Statut.APPROUVE, q.trim(), pageable);
        } else if (categorie != null && zone != null) {
            page = repo.findByStatutAndCategorieAndZoneOrderByNomAsc(Statut.APPROUVE, categorie, zone, pageable);
        } else if (categorie != null) {
            page = repo.findByStatutAndCategorieOrderByNomAsc(Statut.APPROUVE, categorie, pageable);
        } else if (zone != null) {
            page = repo.findByStatutAndZoneOrderByNomAsc(Statut.APPROUVE, zone, pageable);
        } else {
            page = repo.findByStatutOrderByNomAsc(Statut.APPROUVE, pageable);
        }

        return page.map(mapper::toDto);
    }

    /** Détail par slug — cherche dans le cache puis en base */
    @Cacheable(value = "annuaire-detail", key = "#slug")
    public AnnuaireEntreeDto parSlug(String slug) {
        return repo.findBySlug(slug)
            .filter(e -> e.getStatut() == Statut.APPROUVE)
            .map(mapper::toDto)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Entrée non trouvée : " + slug
            ));
    }

    /**
     * Entrées dans un rayon autour d'une position GPS.
     * Utilise la requête spatiale PostGIS ST_DWithin.
     */
    public List<AnnuaireEntreeDto> parProximite(double lat, double lon, double rayonKm) {
        double rayonMetres = (rayonKm > 0 ? rayonKm : defaultRadiusKm) * 1000.0;
        return repo.trouverProches(lat, lon, rayonMetres)
                   .stream()
                   .map(mapper::toDto)
                   .toList();
    }

    /**
     * Endpoint de synchronisation delta PWA.
     *
     * Retourne uniquement les entrées modifiées après `depuis`.
     * Si `depuis` est null → retourne toutes les entrées approuvées (sync initiale).
     * La PWA stocke le timestamp de sync dans IndexedDB.
     */
    public SyncResponse synchroniser(LocalDateTime depuis) {
        List<AnnuaireEntree> entrees;
        if (depuis == null) {
            entrees = repo.findByStatutOrderByModifieLeAsc(Statut.APPROUVE);
            log.info("[Sync Annuaire] Sync initiale → {} entrées", entrees.size());
        } else {
            entrees = repo.findByStatutAndModifieLeAfterOrderByModifieLeAsc(Statut.APPROUVE, depuis);
            log.info("[Sync Annuaire] Delta depuis {} → {} entrées", depuis, entrees.size());
        }

        List<AnnuaireEntreeDto> dtos = entrees.stream().map(mapper::toDto).toList();
        return new SyncResponse(dtos, Instant.now().toString(), dtos.size());
    }

    // ── SOUMISSION PUBLIQUE ───────────────────────────────────────────

    /**
     * Soumet une nouvelle entrée depuis la PWA.
     * Statut initial : EN_ATTENTE (nécessite modération).
     * Gère la déduplication par localId (soumissions hors-ligne multiples).
     */
    @Transactional
    @CacheEvict(value = "annuaire", allEntries = true)
    public AnnuaireEntreeDto soumettre(AnnuaireEntreeRequest request, String auteurRef) {
        // Déduplication — évite les doublons des soumissions PWA hors-ligne
        if (request.localId() != null && repo.existsByLocalId(request.localId())) {
            log.info("[Annuaire] Doublon détecté, localId={}", request.localId());
            return repo.findByLocalId(request.localId())
                       .map(mapper::toDto)
                       .orElseThrow();
        }

        AnnuaireEntree entree = mapper.toEntity(request);
        entree.setStatut(Statut.EN_ATTENTE);
        entree.setSlug(genererSlugUnique(request.nom(), request.zone()));
        entree.setAuteurRef(auteurRef);
        entree.setLocalId(request.localId());

        // Construction du point PostGIS si coordonnées disponibles
        if (request.latitude() != null && request.longitude() != null) {
            entree.setPosition(creerPoint(request.latitude(), request.longitude()));
            entree.setLatitude(request.latitude());
            entree.setLongitude(request.longitude());
        }

        AnnuaireEntree sauvegardee = repo.save(entree);
        log.info("[Annuaire] Nouvelle entrée soumise : {} (slug={})", sauvegardee.getNom(), sauvegardee.getSlug());

        // Notifier les modérateurs
        notifService.notifierNouvelleEntree(sauvegardee);

        return mapper.toDto(sauvegardee);
    }

    // ── ADMINISTRATION — CRUD COMPLET ─────────────────────────────────

    /** Liste admin avec tous les statuts */
    public Page<AnnuaireEntreeAdminDto> listerAdmin(Statut statut, Pageable pageable) {
        Page<AnnuaireEntree> page = (statut != null)
            ? repo.findByStatutOrderByCreeLe(statut, pageable)
            : repo.findAll(pageable);
        return page.map(mapper::toAdminDto);
    }

    /** Détail admin (tous statuts) */
    public AnnuaireEntreeAdminDto detailAdmin(Long id) {
        return repo.findById(id)
            .map(mapper::toAdminDto)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Entrée #" + id + " introuvable"));
    }

    /** Mise à jour partielle par l'admin */
    @Transactional
    @CacheEvict(value = {"annuaire", "annuaire-detail"}, allEntries = true)
    public AnnuaireEntreeAdminDto mettreAJour(Long id, AnnuaireEntreeUpdateRequest request) {
        AnnuaireEntree entree = repo.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Entrée #" + id + " introuvable"));

        mapper.updateEntity(request, entree);

        // Mise à jour du point PostGIS si nouvelles coordonnées fournies
        if (request.latitude() != null && request.longitude() != null) {
            entree.setPosition(creerPoint(request.latitude(), request.longitude()));
            entree.setLatitude(request.latitude());
            entree.setLongitude(request.longitude());
        }

        return mapper.toAdminDto(repo.save(entree));
    }

    /** Supprimer une entrée (admin uniquement) */
    @Transactional
    @CacheEvict(value = {"annuaire", "annuaire-detail"}, allEntries = true)
    public void supprimer(Long id) {
        if (!repo.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Entrée #" + id + " introuvable");
        }
        repo.deleteById(id);
        log.info("[Annuaire] Entrée #{} supprimée", id);
    }

    // ── MODÉRATION ─────────────────────────────────────────────────────

    /** File de modération — entrées EN_ATTENTE, les plus anciennes en premier */
    public Page<AnnuaireEntreeAdminDto> fileModeration(Pageable pageable) {
        return repo.findByStatutOrderByCreeLe(Statut.EN_ATTENTE, pageable)
                   .map(mapper::toAdminDto);
    }

    @Transactional
    @CacheEvict(value = {"annuaire", "annuaire-detail"}, allEntries = true)
    public AnnuaireEntreeAdminDto approuver(Long id) {
        repo.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Entrée #" + id + " introuvable"));

        repo.changerStatut(id, Statut.APPROUVE);
        log.info("[Modération] Entrée #{} approuvée", id);

        return detailAdmin(id);
    }

    @Transactional
    @CacheEvict(value = {"annuaire", "annuaire-detail"}, allEntries = true)
    public AnnuaireEntreeAdminDto rejeter(Long id, String motif) {
        AnnuaireEntree entree = repo.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Entrée #" + id + " introuvable"));

        repo.changerStatut(id, Statut.REJETE);
        log.info("[Modération] Entrée #{} rejetée. Motif : {}", id, motif);

        // Notifier l'auteur si identifié
        notifService.notifierRejet(entree, motif);

        return detailAdmin(id);
    }

    @Transactional
    @CacheEvict(value = {"annuaire", "annuaire-detail"}, allEntries = true)
    public AnnuaireEntreeAdminDto archiver(Long id) {
        repo.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Entrée #" + id + " introuvable"));

        repo.changerStatut(id, Statut.ARCHIVE);
        log.info("[Modération] Entrée #{} archivée", id);

        return detailAdmin(id);
    }

    @Transactional
    @CacheEvict(value = {"annuaire", "annuaire-detail"}, allEntries = true)
    public AnnuaireEntreeAdminDto marquerVerifie(Long id) {
        repo.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Entrée #" + id + " introuvable"));

        repo.marquerVerifie(id, LocalDateTime.now());
        log.info("[Modération] Entrée #{} marquée vérifiée sur le terrain", id);

        return detailAdmin(id);
    }

    // ── STATISTIQUES ───────────────────────────────────────────────────

    public AnnuaireStatsDto statistiques() {
        return new AnnuaireStatsDto(
            repo.countByStatut(Statut.EN_ATTENTE),
            repo.countByStatut(Statut.APPROUVE),
            repo.countByStatut(Statut.REJETE),
            repo.countByStatut(Statut.ARCHIVE),
            repo.countByVerifie(true),
            repo.count()
        );
    }

    // ── EXPORT PDF ─────────────────────────────────────────────────────

    /**
     * Génère un PDF de l'annuaire pour impression et affichage physique
     * dans les villages, centres de santé, écoles.
     */
    public byte[] exporterPdf(String zone) {
        List<AnnuaireEntree> entrees = (zone != null && !zone.isBlank())
            ? repo.findByStatutAndZoneOrderByNomAsc(Statut.APPROUVE, zone, Pageable.unpaged()).getContent()
            : repo.findByStatutOrderByNomAsc(Statut.APPROUVE, Pageable.unpaged()).getContent();

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            PdfWriter   writer   = new PdfWriter(baos);
            PdfDocument pdf      = new PdfDocument(writer);
            Document    document = new Document(pdf);

            // Titre
            String titre = zone != null ? "Annuaire local — " + zone : "Annuaire local complet";
            document.add(new Paragraph(titre)
                .setBold().setFontSize(16)
                .setMarginBottom(12));

            document.add(new Paragraph("Portail Communautaire — Est RDC")
                .setFontSize(10).setFontColor(ColorConstants.GRAY)
                .setMarginBottom(20));

            // Tableau
            Table table = new Table(new float[]{3, 2, 2, 2, 3});
            table.setWidth(com.itextpdf.layout.properties.UnitValue.createPercentValue(100));

            // En-têtes
            for (String h : new String[]{"Nom", "Catégorie", "Zone", "Téléphone", "Adresse"}) {
                table.addHeaderCell(new Cell()
                    .add(new Paragraph(h).setBold().setFontSize(9))
                    .setBackgroundColor(new com.itextpdf.kernel.colors.DeviceRgb(26, 58, 74))
                    .setFontColor(ColorConstants.WHITE)
                    .setPadding(6));
            }

            // Données
            for (AnnuaireEntree e : entrees) {
                table.addCell(cellule(e.getNom()));
                table.addCell(cellule(e.getCategorie().name()));
                table.addCell(cellule(e.getZone() != null ? e.getZone() : "—"));
                table.addCell(cellule(e.getTelephone() != null ? e.getTelephone() : "—"));
                table.addCell(cellule(e.getAdresse() != null ? e.getAdresse() : "—"));
            }

            document.add(table);

            document.add(new Paragraph("Généré le " + java.time.LocalDate.now()
                + " — " + entrees.size() + " entrée(s)")
                .setFontSize(8).setFontColor(ColorConstants.GRAY)
                .setMarginTop(16));

            document.close();
            return baos.toByteArray();

        } catch (Exception e) {
            log.error("[Annuaire] Erreur génération PDF : {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Erreur génération PDF");
        }
    }

    // ── Utilitaires privés ─────────────────────────────────────────────

    private String genererSlugUnique(String nom, String zone) {
        String base = SLUGIFY.slugify((nom != null ? nom : "") + (zone != null ? "-" + zone : ""));
        if (!repo.existsBySlug(base)) return base;

        // Ajouter un suffixe numérique si le slug existe déjà
        int i = 2;
        String candidat;
        do {
            candidat = base + "-" + i++;
        } while (repo.existsBySlug(candidat));
        return candidat;
    }

    private Point creerPoint(BigDecimal latitude, BigDecimal longitude) {
        // Note PostGIS : l'ordre des coordonnées est (longitude, latitude) pour Point
        if (latitude == null || longitude == null) {
            return null;
        }
        double lon = longitude.doubleValue();
        double lat = latitude.doubleValue();
        return GF.createPoint(new Coordinate(lon, lat));
    }

    private Cell cellule(String texte) {
        return new Cell()
            .add(new Paragraph(texte != null ? texte : "").setFontSize(8))
            .setPadding(4);
    }
}
