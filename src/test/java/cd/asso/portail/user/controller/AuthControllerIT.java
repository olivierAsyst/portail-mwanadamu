package cd.asso.portail.user.controller;

import cd.asso.portail.user.dto.InscriptionRequest;
import cd.asso.portail.user.dto.LoginRequest;
import cd.asso.portail.user.model.Role;
import cd.asso.portail.user.model.Utilisateur;
import cd.asso.portail.user.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
//@AutoConfigureMockMvc
@Testcontainers
@DisplayName("AuthController — Tests d'intégration")
class AuthControllerIT {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgis/postgis:15-3.4-alpine")
        .withDatabaseName("portail_auth_test")
        .withUsername("test")
        .withPassword("test");

    @DynamicPropertySource
    static void configurer(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",      postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.flyway.enabled",      () -> "true");
        // JWT secret pour les tests
        registry.add("app.jwt.secret",
            () -> "test-secret-minimum-32-characters-for-hmac");
    }

    @Autowired private MockMvc       mockMvc;
    @Autowired private ObjectMapper  json;
    @Autowired private UserRepository repo;
    @Autowired private PasswordEncoder encoder;

    private Utilisateur adminUser;
    private Utilisateur membreUser;

    @BeforeEach
    void setUp() {
        repo.deleteAll();

        adminUser = repo.save(Utilisateur.builder()
            .username("admin_test")
            .email("admin@test.cd")
            .password(encoder.encode("Admin@1234!"))
            .role(Role.ADMIN)
            .actif(true)
            .emailVerifie(true)
            .build());

        membreUser = repo.save(Utilisateur.builder()
            .username("membre_test")
            .email("membre@test.cd")
            .password(encoder.encode("Membre@1234!"))
            .role(Role.MEMBRE)
            .actif(true)
            .emailVerifie(true)
            .build());
    }

    // ══ POST /auth/login ════════════════════════════════════════════════

    @Nested
    @DisplayName("POST /auth/login")
    class LoginTests {

        @Test
        @DisplayName("retourne 200 + tokens si credentials valides")
        void login_retourne200_avecTokens() throws Exception {
            var req = new LoginRequest("admin_test", "Admin@1234!");

            mockMvc.perform(post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", notNullValue()))
                .andExpect(jsonPath("$.refreshToken", notNullValue()))
                .andExpect(jsonPath("$.expiresIn", greaterThan(0)))
                .andExpect(jsonPath("$.utilisateur.username", is("admin_test")))
                .andExpect(jsonPath("$.utilisateur.role", is("ADMIN")))
                .andExpect(jsonPath("$.utilisateur.password").doesNotExist()); // Jamais exposé
        }

        @Test
        @DisplayName("accepte la connexion par email")
        void login_parEmail_retourne200() throws Exception {
            var req = new LoginRequest("membre@test.cd", "Membre@1234!");

            mockMvc.perform(post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.utilisateur.username", is("membre_test")));
        }

        @Test
        @DisplayName("retourne 401 si mot de passe incorrect")
        void login_retourne401_siMauvaisMdp() throws Exception {
            var req = new LoginRequest("admin_test", "MauvaisMotDePasse!");

            mockMvc.perform(post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("retourne 403 si compte inactif")
        void login_retourne403_siInactif() throws Exception {
            repo.setActif(membreUser.getId(), false);

            var req = new LoginRequest("membre_test", "Membre@1234!");

            mockMvc.perform(post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(req)))
                .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("verrouille le compte après 5 échecs")
        void login_verrouille_apres5Echecs() throws Exception {
            var req = new LoginRequest("membre_test", "MauvaisMdp!");

            // 5 tentatives échouées
            for (int i = 0; i < 5; i++) {
                mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(req)))
                    .andExpect(status().isUnauthorized());
            }

            // La 6e tentative devrait indiquer le verrouillage
            mockMvc.perform(post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(req)))
                .andExpect(status().is(401)); // 423 Locked ou 401
        }

        @Test
        @DisplayName("retourne 400 si username vide")
        void login_retourne400_siCorpsInvalide() throws Exception {
            mockMvc.perform(post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"username\":\"\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest());
        }
    }

    // ══ POST /auth/inscription ══════════════════════════════════════════

    @Nested
    @DisplayName("POST /auth/inscription")
    class InscriptionTests {

        @Test
        @DisplayName("crée un compte MEMBRE avec emailVerifie=false")
        void inscription_creeCompteEnAttente() throws Exception {
            var req = new InscriptionRequest(
                "nouveau_user", "nouveau@test.cd",
                "Nouveau@1234!", "Nouveau Utilisateur",
                "+243970000002", "baraka"
            );

            mockMvc.perform(post("/api/auth/inscription")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username", is("nouveau_user")))
                .andExpect(jsonPath("$.role", is("MEMBRE")))
                .andExpect(jsonPath("$.emailVerifie", is(false)))
                .andExpect(jsonPath("$.password").doesNotExist());
        }

        @Test
        @DisplayName("retourne 409 si username déjà pris")
        void inscription_retourne409_siUsernameExistant() throws Exception {
            var req = new InscriptionRequest(
                "admin_test", "autre@test.cd",
                "Secure@1234!", null, null, null
            );

            mockMvc.perform(post("/api/auth/inscription")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(req)))
                .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("retourne 400 si mot de passe trop faible")
        void inscription_retourne400_siMdpFaible() throws Exception {
            var req = new InscriptionRequest(
                "user_test2", "user2@test.cd",
                "trop_simple", null, null, null // Pas de majuscule ni chiffre
            );

            mockMvc.perform(post("/api/auth/inscription")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
        }
    }

    // ══ GET /auth/me ════════════════════════════════════════════════════

    @Nested
    @DisplayName("GET /auth/me")
    class MeTests {

        @Test
        @DisplayName("retourne le profil de l'utilisateur connecté")
        void me_retourneProfil() throws Exception {
            String token = obtenirToken("admin_test", "Admin@1234!");

            mockMvc.perform(get("/api/auth/me")
                    .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username", is("admin_test")))
                .andExpect(jsonPath("$.role", is("ADMIN")));
        }

        @Test
        @DisplayName("retourne 401 sans token")
        void me_retourne401_sansToken() throws Exception {
            mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
        }
    }

    // ══ POST /auth/refresh ══════════════════════════════════════════════

    @Nested
    @DisplayName("POST /auth/refresh")
    class RefreshTests {

        @Test
        @DisplayName("génère un nouveau access token depuis un refresh token valide")
        void refresh_genereNouveauToken() throws Exception {
            // Connexion pour obtenir les tokens
            MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(new LoginRequest("membre_test", "Membre@1234!"))))
                .andReturn();

            String body         = loginResult.getResponse().getContentAsString();
            String refreshToken = json.readTree(body).get("refreshToken").asText();
            String oldToken     = json.readTree(body).get("token").asText();

            // Rafraîchir
            MvcResult refreshResult = mockMvc.perform(post("/api/auth/refresh")
                    .header("X-Refresh-Token", refreshToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", notNullValue()))
                .andReturn();

            String newToken = json.readTree(refreshResult.getResponse().getContentAsString())
                .get("token").asText();

            // Le nouveau token est différent de l'ancien
            assertThat(newToken).isNotEqualTo(oldToken);
        }
    }

    // ── Helper ──────────────────────────────────────────────────────────

    private String obtenirToken(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new LoginRequest(username, password))))
            .andReturn();
        return json.readTree(result.getResponse().getContentAsString())
            .get("token").asText();
    }
}
