package cd.asso.portail.annuaire.controller;

import cd.asso.portail.annuaire.dto.AnnuaireEntreeRequest;
import cd.asso.portail.annuaire.model.AnnuaireEntree;
import cd.asso.portail.annuaire.model.AnnuaireEntree.Categorie;
import cd.asso.portail.annuaire.model.AnnuaireEntree.Statut;
import cd.asso.portail.annuaire.repository.AnnuaireRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Tests d'intégration — PostgreSQL + PostGIS réels via Testcontainers.
 * Pas de H2 — on teste avec la vraie base de données.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
//@AutoConfigureMockMvc
@Testcontainers
@DisplayName("AnnuaireController — Tests d'intégration")
class AnnuaireControllerIT {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgis/postgis:15-3.4-alpine")
        .withDatabaseName("portail_test")
        .withUsername("test")
        .withPassword("test");

    @DynamicPropertySource
    static void configurer(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",      postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        // En test : Flyway crée le schéma automatiquement
        registry.add("spring.flyway.enabled", () -> "true");
    }

    @Autowired private MockMvc    mockMvc;
    @Autowired private ObjectMapper json;
    @Autowired private AnnuaireRepository repo;

    @BeforeEach
    void setUp() {
        repo.deleteAll();
    }

    // ── GET /annuaire ─────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /annuaire : retourne uniquement les entrées approuvées")
    void lister_retourneSeulementApprouvees() throws Exception {
        repo.save(entree("Pharmacie A", "uvira", Statut.APPROUVE));
        repo.save(entree("Pharmacie B", "uvira", Statut.EN_ATTENTE));

        mockMvc.perform(get("/api/annuaire"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content", hasSize(1)))
            .andExpect(jsonPath("$.content[0].nom", is("Pharmacie A")));
    }

    @Test
    @DisplayName("GET /annuaire : filtre par catégorie")
    void lister_filtreParCategorie() throws Exception {
        repo.save(entree("Pharmacie", "uvira", Statut.APPROUVE, Categorie.SANTE));
        repo.save(entree("École",     "uvira", Statut.APPROUVE, Categorie.EDUCATION));

        mockMvc.perform(get("/api/annuaire").param("categorie", "SANTE"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content", hasSize(1)))
            .andExpect(jsonPath("$.content[0].nom", is("Pharmacie")));
    }

    // ── GET /annuaire/sync ────────────────────────────────────────────────

    @Test
    @DisplayName("GET /annuaire/sync : sync initiale retourne toutes les entrées")
    void sync_initiale_retourneTout() throws Exception {
        repo.save(entree("Pharmacie", "uvira", Statut.APPROUVE));

        mockMvc.perform(get("/api/annuaire/sync"))
            .andExpect(status().isOk())
            .andExpect(header().exists("X-Sync-Timestamp"))
            .andExpect(header().string("X-Delta-Count", "1"))
            .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    @DisplayName("GET /annuaire/sync : delta depuis timestamp passé retourne 0 si rien de nouveau")
    void sync_delta_retourne0_siRienDeNouveau() throws Exception {
        // Créer une entrée AVANT le timestamp de référence
        AnnuaireEntree entree = repo.save(entree("Pharmacie", "uvira", Statut.APPROUVE));

        // Depuis maintenant = aucune entrée modifiée après
        String depuis = LocalDateTime.now().plusMinutes(1).toString();

        mockMvc.perform(get("/api/annuaire/sync").param("depuis", depuis))
            .andExpect(status().isOk())
            .andExpect(header().string("X-Delta-Count", "0"))
            .andExpect(jsonPath("$", hasSize(0)));
    }

    // ── GET /annuaire/{slug} ──────────────────────────────────────────────

    @Test
    @DisplayName("GET /annuaire/{slug} : retourne 200 si trouvé et approuvé")
    void parSlug_retourne200() throws Exception {
        repo.save(entree("Pharmacie", "uvira", Statut.APPROUVE));

        mockMvc.perform(get("/api/annuaire/pharmacie-uvira"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.nom", is("Pharmacie")));
    }

    @Test
    @DisplayName("GET /annuaire/{slug} : retourne 404 si non trouvé")
    void parSlug_retourne404_siAbsent() throws Exception {
        mockMvc.perform(get("/api/annuaire/inexistant"))
            .andExpect(status().isNotFound());
    }

    // ── POST /annuaire ────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /annuaire : soumet une nouvelle entrée en EN_ATTENTE")
    void soumettre_creeeEntreeEnAttente() throws Exception {
        var request = new AnnuaireEntreeRequest(
            "Nouvelle Pharmacie", Categorie.SANTE,
            "uvira", "Kalundu",
            "Avenue Uvira", "+243970000001",
            "Lun-Ven 8h-17h", "Grande pharmacie bien fournie",
            BigDecimal.valueOf(-3.4123), BigDecimal.valueOf(29.1456), "local-id-test-001"
        );

        mockMvc.perform(post("/api/annuaire")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(request)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.nom", is("Nouvelle Pharmacie")))
            .andExpect(jsonPath("$.statut", is("EN_ATTENTE")))
            .andExpect(jsonPath("$.slug", notNullValue()));
    }

    @Test
    @DisplayName("POST /annuaire : retourne 400 si nom vide")
    void soumettre_retourne400_siNomVide() throws Exception {
        var request = new AnnuaireEntreeRequest(
            "", Categorie.SANTE, "uvira",
            null, null, null, null, null, null, null, null
        );

        mockMvc.perform(post("/api/annuaire")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(request)))
            .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /annuaire : déduplique les soumissions hors-ligne par localId")
    void soumettre_deduplique_parLocalId() throws Exception {
        String localId = "offline-uuid-dedup-test";

        // Première soumission
        var request = new AnnuaireEntreeRequest(
            "Pharmacie Offline", Categorie.SANTE, "uvira",
            null, null, null, null, null, null, null, localId
        );

        mockMvc.perform(post("/api/annuaire")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(request)))
            .andExpect(status().isCreated());

        // Deuxième soumission avec le même localId (hors-ligne doublon)
        mockMvc.perform(post("/api/annuaire")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(request)))
            .andExpect(status().isCreated()); // Pas d'erreur, retourne l'existante

        // Vérifier qu'une seule entrée est en base
        assert repo.count() == 1;
    }

    // ── Helpers ───────────────────────────────────────────────────────────

    private AnnuaireEntree entree(String nom, String zone, Statut statut) {
        return entree(nom, zone, statut, Categorie.SANTE);
    }

    private AnnuaireEntree entree(String nom, String zone, Statut statut, Categorie cat) {
        return AnnuaireEntree.builder()
            .slug(nom.toLowerCase().replace(" ", "-") + "-" + zone)
            .nom(nom)
            .categorie(cat)
            .zone(zone)
            .statut(statut)
            .verifie(false)
            .build();
    }
}
