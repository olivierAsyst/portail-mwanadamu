package cd.asso.portail.user.service;

import cd.asso.portail.user.dto.*;
import cd.asso.portail.user.mapper.UserMapper;
import cd.asso.portail.user.model.Role;
import cd.asso.portail.user.model.Utilisateur;
import cd.asso.portail.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserService — Tests unitaires")
class UserServiceTest {

    @Mock private UserRepository  repo;
    @Mock private UserMapper      mapper;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JavaMailSender  mailSender;

    @InjectMocks
    private UserService service;

    private Utilisateur utilisateurActif;
    private UtilisateurDto dto;

    @BeforeEach
    void setUp() {
        utilisateurActif = Utilisateur.builder()
            .id(1L)
            .username("bagule")
            .email("bagule@asso.cd")
            .password("$2a$12$hash")
            .nomComplet("Bagule Dev")
            .zone("uvira")
            .role(Role.MEMBRE)
            .actif(true)
            .emailVerifie(true)
            .tentativesEchec(0)
            .compteVerrouille(false)
            .creeLe(LocalDateTime.now())
            .modifieLe(LocalDateTime.now())
            .build();

        dto = new UtilisateurDto(
            1L, "bagule", "bagule@asso.cd", "Bagule Dev",
            null, "uvira", Role.MEMBRE,
            true, true,
            LocalDateTime.now(), LocalDateTime.now(), null
        );
    }

    // ══ Inscription ════════════════════════════════════════════════════

    @Nested
    @DisplayName("inscrire()")
    class InscrireTests {

        private InscriptionRequest request;

        @BeforeEach
        void setUp() {
            request = new InscriptionRequest(
                "nouveauUser", "nouveau@test.cd",
                "Secure@1234!", "Nouveau User",
                "+243970000001", "uvira"
            );
        }

        @Test
        @DisplayName("crée le compte avec rôle MEMBRE et emailVerifie=false")
        void creerCompte_roleMembreEtEmailNonVerifie() {
            when(repo.existsByUsername("nouveauUser")).thenReturn(false);
            when(repo.existsByEmail("nouveau@test.cd")).thenReturn(false);
            when(mapper.fromInscription(request)).thenReturn(utilisateurActif);
            when(passwordEncoder.encode("Secure@1234!")).thenReturn("$hash$");
            when(repo.save(any())).thenReturn(utilisateurActif);
            when(mapper.toDto(utilisateurActif)).thenReturn(dto);

            UtilisateurDto result = service.inscrire(request);

            assertThat(result).isNotNull();
            verify(repo).save(argThat(u ->
                u.getRole() == Role.MEMBRE &&
                !u.isEmailVerifie() &&
                u.getVerificationToken() != null
            ));
        }

        @Test
        @DisplayName("lance CONFLICT si username déjà pris")
        void lancerConflict_siUsernameExistant() {
            when(repo.existsByUsername("nouveauUser")).thenReturn(true);

            assertThatThrownBy(() -> service.inscrire(request))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(e -> ((ResponseStatusException) e).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);

            verify(repo, never()).save(any());
        }

        @Test
        @DisplayName("lance CONFLICT si email déjà utilisé")
        void lancerConflict_siEmailExistant() {
            when(repo.existsByUsername(any())).thenReturn(false);
            when(repo.existsByEmail("nouveau@test.cd")).thenReturn(true);

            assertThatThrownBy(() -> service.inscrire(request))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(e -> ((ResponseStatusException) e).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
        }
    }

    // ══ Vérification email ═════════════════════════════════════════════

    @Nested
    @DisplayName("verifierEmail()")
    class VerifierEmailTests {

        @Test
        @DisplayName("valide l'email avec un token valide")
        void validerEmail_avecTokenValide() {
            utilisateurActif.setEmailVerifie(false);
            utilisateurActif.setVerificationToken("token-valide-123");
            when(repo.findByVerificationToken("token-valide-123"))
                .thenReturn(Optional.of(utilisateurActif));
            doNothing().when(repo).validerEmail(1L);

            MessageResponse res = service.verifierEmail("token-valide-123");

            assertThat(res.message()).contains("succès");
            verify(repo).validerEmail(1L);
        }

        @Test
        @DisplayName("lance BAD_REQUEST si token invalide")
        void lancerBadRequest_siTokenInvalide() {
            when(repo.findByVerificationToken("token-invalide"))
                .thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.verifierEmail("token-invalide"))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(e -> ((ResponseStatusException) e).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        }

        @Test
        @DisplayName("retourne message si email déjà vérifié")
        void retournerMessage_siDejaVerifie() {
            utilisateurActif.setEmailVerifie(true);
            utilisateurActif.setVerificationToken("token-123");
            when(repo.findByVerificationToken("token-123"))
                .thenReturn(Optional.of(utilisateurActif));

            MessageResponse res = service.verifierEmail("token-123");

            assertThat(res.message()).contains("déjà vérifié");
            verify(repo, never()).validerEmail(any());
        }
    }

    // ══ Changement de mot de passe ═════════════════════════════════════

    @Nested
    @DisplayName("changerPassword()")
    class ChangerPasswordTests {

        @Test
        @DisplayName("change le mot de passe si l'ancien est correct")
        void changerPassword_avecAncienCorrect() {
            // Simule l'utilisateur connecté via SecurityContext
            mockSecurityContext("bagule");
            when(repo.findByUsername("bagule")).thenReturn(Optional.of(utilisateurActif));
            when(passwordEncoder.matches("AncienMdp@1", "$2a$12$hash")).thenReturn(true);
            when(passwordEncoder.encode("NouveauMdp@2")).thenReturn("$new_hash$");
            doNothing().when(repo).updatePassword(anyLong(), anyString());

            var req = new ChangePasswordRequest("AncienMdp@1", "NouveauMdp@2");
            MessageResponse res = service.changerPassword(req);

            assertThat(res.message()).contains("succès");
            verify(repo).updatePassword(1L, "$new_hash$");
        }

        @Test
        @DisplayName("lance BAD_REQUEST si l'ancien mot de passe est incorrect")
        void lancerBadRequest_siAncienIncorrect() {
            mockSecurityContext("bagule");
            when(repo.findByUsername("bagule")).thenReturn(Optional.of(utilisateurActif));
            when(passwordEncoder.matches("MauvaisMdp", "$2a$12$hash")).thenReturn(false);

            var req = new ChangePasswordRequest("MauvaisMdp", "NouveauMdp@2");

            assertThatThrownBy(() -> service.changerPassword(req))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(e -> ((ResponseStatusException) e).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        }
    }

    // ══ Administration ═════════════════════════════════════════════════

    @Nested
    @DisplayName("creerParAdmin()")
    class CreerParAdminTests {

        @Test
        @DisplayName("crée un utilisateur avec email validé directement")
        void creer_avecEmailValide() {
            var req = new CreateUserRequest(
                "moderateur1", "modo@asso.cd", "Secure@1234!",
                "Modérateur 1", null, "baraka", Role.MODERATEUR
            );
            when(repo.existsByUsername("moderateur1")).thenReturn(false);
            when(repo.existsByEmail("modo@asso.cd")).thenReturn(false);
            when(mapper.fromCreate(req)).thenReturn(utilisateurActif);
            when(passwordEncoder.encode("Secure@1234!")).thenReturn("$hash$");
            when(repo.save(any())).thenReturn(utilisateurActif);
            when(mapper.toAdminDto(any())).thenReturn(mock(UtilisateurAdminDto.class));

            service.creerParAdmin(req);

            verify(repo).save(argThat(u ->
                u.isEmailVerifie() &&
                u.isActif()
            ));
        }
    }

    @Nested
    @DisplayName("deverrouiller()")
    class DeverrouillerTests {

        @Test
        @DisplayName("déverrouille un compte existant")
        void deverrouiller_compteExistant() {
            when(repo.existsById(1L)).thenReturn(true);
            doNothing().when(repo).deverrouiller(1L);

            MessageResponse res = service.deverrouiller(1L);

            assertThat(res.message()).contains("déverrouillé");
            verify(repo).deverrouiller(1L);
        }

        @Test
        @DisplayName("lance NOT_FOUND si utilisateur inexistant")
        void lancerNotFound_siInexistant() {
            when(repo.existsById(99L)).thenReturn(false);

            assertThatThrownBy(() -> service.deverrouiller(99L))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(e -> ((ResponseStatusException) e).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        }
    }

    // ══ Statistiques ════════════════════════════════════════════════════

    @Test
    @DisplayName("statistiques() retourne les bons compteurs")
    void statistiques_retourneCompteurs() {
        when(repo.count()).thenReturn(100L);
        when(repo.countByActif(true)).thenReturn(85L);
        when(repo.countByRole(Role.ADMIN)).thenReturn(2L);
        when(repo.countByRole(Role.MODERATEUR)).thenReturn(5L);
        when(repo.countByRole(Role.MEMBRE)).thenReturn(78L);
        when(repo.countByCompteVerrouille(true)).thenReturn(3L);

        UserService.UserStatsDto stats = service.statistiques();

        assertThat(stats.total()).isEqualTo(100L);
        assertThat(stats.actifs()).isEqualTo(85L);
        assertThat(stats.admins()).isEqualTo(2L);
        assertThat(stats.verrouilles()).isEqualTo(3L);
    }

    // ── Helper : simuler le SecurityContext ────────────────────────────

    private void mockSecurityContext(String username) {
        var auth = mock(org.springframework.security.core.Authentication.class);
        when(auth.getName()).thenReturn(username);
        var ctx = mock(org.springframework.security.core.context.SecurityContext.class);
        when(ctx.getAuthentication()).thenReturn(auth);
        org.springframework.security.core.context.SecurityContextHolder.setContext(ctx);
    }
}
