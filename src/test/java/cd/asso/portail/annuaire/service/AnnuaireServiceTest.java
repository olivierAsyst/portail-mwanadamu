package cd.asso.portail.annuaire.service;

import cd.asso.portail.annuaire.dto.*;
import cd.asso.portail.annuaire.mapper.AnnuaireMapper;
import cd.asso.portail.annuaire.model.AnnuaireEntree;
import cd.asso.portail.annuaire.model.AnnuaireEntree.Statut;
import cd.asso.portail.annuaire.repository.AnnuaireRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AnnuaireService — Tests unitaires")
class AnnuaireServiceTest {

    @Mock private AnnuaireRepository repo;
    @Mock private AnnuaireMapper     mapper;
    @Mock private AnnuaireNotificationService notifService;

    @InjectMocks
    private AnnuaireService service;

    private AnnuaireEntree entreeApprouvee;
    private AnnuaireEntreeDto dto;

    @BeforeEach
    void setUp() {
        entreeApprouvee = AnnuaireEntree.builder()
            .id(1L)
            .slug("pharmacie-du-centre-uvira")
            .nom("Pharmacie du Centre")
            .categorie(AnnuaireEntree.Categorie.SANTE)
            .zone("uvira")
            .statut(Statut.APPROUVE)
            .verifie(true)
            .modifieLe(LocalDateTime.now())
            .creeLe(LocalDateTime.now())
            .build();

        dto = new AnnuaireEntreeDto(
            1L, "pharmacie-du-centre-uvira", "Pharmacie du Centre",
            AnnuaireEntree.Categorie.SANTE, null, null,
            null, null, null, null, "uvira", null,
            Statut.APPROUVE, true,
            LocalDateTime.now(), LocalDateTime.now()
        );
    }

    // ── parSlug ──────────────────────────────────────────────────────────

    @Test
    @DisplayName("parSlug : retourne le DTO si l'entrée est approuvée")
    void parSlug_retourneDto_siApprouvee() {
        when(repo.findBySlug("pharmacie-du-centre-uvira"))
            .thenReturn(Optional.of(entreeApprouvee));
        when(mapper.toDto(entreeApprouvee)).thenReturn(dto);

        AnnuaireEntreeDto result = service.parSlug("pharmacie-du-centre-uvira");

        assertThat(result).isNotNull();
        assertThat(result.nom()).isEqualTo("Pharmacie du Centre");
        verify(repo).findBySlug("pharmacie-du-centre-uvira");
    }

    @Test
    @DisplayName("parSlug : lance 404 si entrée non trouvée")
    void parSlug_lance404_siAbsente() {
        when(repo.findBySlug("inconnu")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.parSlug("inconnu"))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(e -> ((ResponseStatusException) e).getStatusCode())
            .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("parSlug : lance 404 si entrée non approuvée")
    void parSlug_lance404_siNonApprouvee() {
        entreeApprouvee.setStatut(Statut.EN_ATTENTE);
        when(repo.findBySlug("pharmacie-du-centre-uvira"))
            .thenReturn(Optional.of(entreeApprouvee));

        assertThatThrownBy(() -> service.parSlug("pharmacie-du-centre-uvira"))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(e -> ((ResponseStatusException) e).getStatusCode())
            .isEqualTo(HttpStatus.NOT_FOUND);
    }

    // ── synchroniser ─────────────────────────────────────────────────────

    @Test
    @DisplayName("synchroniser : sync initiale retourne toutes les entrées approuvées")
    void synchroniser_syncInitiale_retourneTout() {
        when(repo.findByStatutOrderByModifieLeAsc(Statut.APPROUVE))
            .thenReturn(List.of(entreeApprouvee));
        when(mapper.toDto(entreeApprouvee)).thenReturn(dto);

        SyncResponse result = service.synchroniser(null);

        assertThat(result.count()).isEqualTo(1);
        assertThat(result.entrees()).hasSize(1);
        assertThat(result.syncTimestamp()).isNotBlank();
    }

    @Test
    @DisplayName("synchroniser : delta depuis un timestamp retourne uniquement les nouvelles")
    void synchroniser_delta_retourneSeulementNouveaux() {
        LocalDateTime depuis = LocalDateTime.now().minusHours(1);
        when(repo.findByStatutAndModifieLeAfterOrderByModifieLeAsc(Statut.APPROUVE, depuis))
            .thenReturn(List.of(entreeApprouvee));
        when(mapper.toDto(entreeApprouvee)).thenReturn(dto);

        SyncResponse result = service.synchroniser(depuis);

        assertThat(result.count()).isEqualTo(1);
        verify(repo).findByStatutAndModifieLeAfterOrderByModifieLeAsc(Statut.APPROUVE, depuis);
        verify(repo, never()).findByStatutOrderByModifieLeAsc(any());
    }

    // ── soumettre ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("soumettre : déduplique par localId si déjà soumis hors-ligne")
    void soumettre_deduplique_parLocalId() {
        String localId = "uuid-offline-1234";
        when(repo.existsByLocalId(localId)).thenReturn(true);
        when(repo.findByLocalId(localId)).thenReturn(Optional.of(entreeApprouvee));
        when(mapper.toDto(entreeApprouvee)).thenReturn(dto);

        var request = new AnnuaireEntreeRequest(
            "Pharmacie du Centre", AnnuaireEntree.Categorie.SANTE,
            "uvira", null, null, null, null, null, null, null, localId
        );

        AnnuaireEntreeDto result = service.soumettre(request, null);

        assertThat(result).isEqualTo(dto);
        verify(repo, never()).save(any()); // Pas de sauvegarde si doublon
    }

    @Test
    @DisplayName("soumettre : nouvelle entrée est sauvegardée en EN_ATTENTE")
    void soumettre_nouvellEntree_enAttente() {
        when(repo.existsByLocalId(any())).thenReturn(false);
        when(repo.existsBySlug(any())).thenReturn(false);
        when(mapper.toEntity(any())).thenReturn(entreeApprouvee);
        when(repo.save(any())).thenReturn(entreeApprouvee);
        when(mapper.toDto(entreeApprouvee)).thenReturn(dto);
        doNothing().when(notifService).notifierNouvelleEntree(any());

        var request = new AnnuaireEntreeRequest(
            "Nouvelle Pharmacie", AnnuaireEntree.Categorie.SANTE,
            "uvira", null, null, null, null, null, null, null, null
        );

        service.soumettre(request, "user@test.cd");

        verify(repo).save(argThat(e -> e.getStatut() == Statut.EN_ATTENTE));
        verify(notifService).notifierNouvelleEntree(any());
    }

    // ── approuver / rejeter ───────────────────────────────────────────────

    @Test
    @DisplayName("approuver : change le statut en APPROUVE")
    void approuver_changesStatutEnApprouve() {
        when(repo.findById(1L)).thenReturn(Optional.of(entreeApprouvee));
        when(mapper.toAdminDto(any())).thenReturn(mock(AnnuaireEntreeAdminDto.class));

        service.approuver(1L);

        verify(repo).changerStatut(1L, Statut.APPROUVE);
    }

    @Test
    @DisplayName("rejeter : change le statut en REJETE et notifie")
    void rejeter_changesStatutEtNotifie() {
        when(repo.findById(1L)).thenReturn(Optional.of(entreeApprouvee));
        when(mapper.toAdminDto(any())).thenReturn(mock(AnnuaireEntreeAdminDto.class));
        doNothing().when(notifService).notifierRejet(any(), any());

        service.rejeter(1L, "Doublon existant");

        verify(repo).changerStatut(1L, Statut.REJETE);
        verify(notifService).notifierRejet(eq(entreeApprouvee), eq("Doublon existant"));
    }

    @Test
    @DisplayName("statistiques : retourne le bon comptage")
    void statistiques_retourneComptageCorrect() {
        when(repo.countByStatut(Statut.EN_ATTENTE)).thenReturn(3L);
        when(repo.countByStatut(Statut.APPROUVE)).thenReturn(42L);
        when(repo.countByStatut(Statut.REJETE)).thenReturn(1L);
        when(repo.countByStatut(Statut.ARCHIVE)).thenReturn(0L);
        when(repo.countByVerifie(true)).thenReturn(15L);
        when(repo.count()).thenReturn(46L);

        AnnuaireStatsDto stats = service.statistiques();

        assertThat(stats.enAttente()).isEqualTo(3L);
        assertThat(stats.approuvees()).isEqualTo(42L);
        assertThat(stats.total()).isEqualTo(46L);
    }
}
