package cd.asso.portail.annuaire.service;

import cd.asso.portail.annuaire.model.AnnuaireEntree;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Notifications email asynchrones vers les modérateurs.
 * @Async : ne bloque pas la réponse HTTP pendant l'envoi du mail.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AnnuaireNotificationService {

    private final JavaMailSender mailSender;

    @Value("${app.annuaire.moderateurs-email:moderateur@ton-association.cd}")
    private String moderateursEmail;

    @Async
    public void notifierNouvelleEntree(AnnuaireEntree entree) {
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setTo(moderateursEmail);
            msg.setSubject("[Portail RDC] Nouvelle entrée à modérer : " + entree.getNom());
            msg.setText("""
                Une nouvelle entrée a été soumise à l'annuaire.

                Nom       : %s
                Catégorie : %s
                Zone      : %s
                Adresse   : %s

                Connectez-vous au tableau de bord admin pour valider ou rejeter.
                """.formatted(
                    entree.getNom(),
                    entree.getCategorie(),
                    entree.getZone() != null ? entree.getZone() : "—",
                    entree.getAdresse() != null ? entree.getAdresse() : "—"
            ));
            mailSender.send(msg);
            log.debug("[Notif] Email envoyé pour nouvelle entrée : {}", entree.getNom());
        } catch (Exception e) {
            log.warn("[Notif] Impossible d'envoyer l'email de notification : {}", e.getMessage());
        }
    }

    @Async
    public void notifierRejet(AnnuaireEntree entree, String motif) {
        // Notification uniquement si l'auteur est identifiable
        if (entree.getAuteurRef() == null) return;
        log.debug("[Notif] Rejet notifié pour entrée #{} (motif: {})", entree.getId(), motif);
    }
}
