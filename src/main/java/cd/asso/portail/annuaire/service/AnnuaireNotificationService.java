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
    public void notifierNouvelleEntree(AnnuaireEntree e) {
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setTo(moderateursEmail);
            msg.setSubject("[Portail RDC] Nouvelle entrée à modérer : " + e.getNom());
            msg.setText("Nom: " + e.getNom() + "\nCatégorie: " + e.getCategorie()
                    + "\nZone: " + (e.getZone() != null ? e.getZone() : "—")
                    + "\n\nConnectez-vous pour modérer.");
            mailSender.send(msg);
        } catch (Exception ex) {
            log.warn("[Notif] Impossible d'envoyer l'email : {}", ex.getMessage());
        }
    }

    @Async
    public void notifierRejet(AnnuaireEntree entree, String motif) {
        // Notification uniquement si l'auteur est identifiable
        if (entree.getAuteurRef() == null) return;
        log.debug("[Notif] Rejet notifié pour entrée #{} (motif: {})", entree.getId(), motif);
    }
}
