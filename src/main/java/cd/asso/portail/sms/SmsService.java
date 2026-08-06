package cd.asso.portail.sms;

import com.fazecast.jSerialComm.SerialPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Service d'envoi SMS — double mode :
 *
 * 1. KANNEL (recommandé en production)
 *    → HTTP vers le daemon Kannel sur localhost:13013
 *    → apt install kannel + configuration bearerbox/smsbox
 *    → Plus robuste, reconnexion automatique, file d'attente
 *
 * 2. MODEM (port série USB direct via jSerialComm)
 *    → Modem Huawei E1750 / E3131 / E173 branché en USB
 *    → Commandes AT directement vers /dev/ttyUSB0
 *    → jSerialComm 2.11.0 remplace RxTx (obsolète depuis 2007)
 *    → Compatible Java 17+, Linux/Windows, ARM64
 *
 * Utilisation :
 *   smsService.envoyer("+243970000000", "Nouvelle entrée soumise à l'annuaire");
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class SmsService {

    // RestClient Spring Framework 7 — remplace RestTemplate (plus moderne, fluent API)
    private final RestClient restClient;

    @Value("${app.sms.mode:KANNEL}")
    private String mode;

    @Value("${app.sms.kannel.url:http://localhost:13013/cgi-bin/sendsms}")
    private String kannelUrl;

    @Value("${app.sms.kannel.username:kannel}")
    private String kannelUser;

    @Value("${app.sms.kannel.password:changeme}")
    private String kannelPassword;

    @Value("${app.sms.kannel.from:PortailRDC}")
    private String kannelFrom;

    @Value("${app.sms.modem.port:/dev/ttyUSB0}")
    private String modemPort;

    @Value("${app.sms.modem.baud-rate:19200}")
    private int baudRate;

    /**
     * Envoie un SMS à un seul destinataire.
     *
     * @param numero  Format international : +243XXXXXXXXX
     * @param message Max 160 caractères (SMS standard GSM7)
     */
    public boolean envoyer(String numero, String message) {
        log.info("[SMS] Envoi → {} | mode={} | chars={}",
            masquer(numero), mode, message.length());

        if (message.length() > 160) {
            log.warn("[SMS] Message > 160 chars — sera découpé en {} parties",
                (int) Math.ceil(message.length() / 153.0));
        }

        return switch (mode.toUpperCase()) {
            case "KANNEL" -> envoyerViaKannel(numero, message);
            case "MODEM"  -> envoyerViaModem(numero, message);
            default -> {
                log.error("[SMS] Mode inconnu : '{}'. Valeurs : KANNEL | MODEM", mode);
                yield false;
            }
        };
    }

    /**
     * Envoi groupé vers plusieurs numéros.
     * Pause 500ms entre chaque envoi pour ne pas saturer le modem.
     */
    public ResultatEnvoi envoyerGroupe(List<String> numeros, String message) {
        int succes = 0, echecs = 0;

        for (String numero : numeros) {
            if (envoyer(numero, message)) {
                succes++;
            } else {
                echecs++;
            }
            try {
                Thread.sleep(500); // Pause anti-saturation modem
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }

        log.info("[SMS] Groupe : {}/{} envoyés", succes, numeros.size());
        return new ResultatEnvoi(succes, echecs);
    }

    // ── Envoi via Kannel ──────────────────────────────────────────────────
    // Kannel retourne "0: Accepted for delivery" en succès
    private boolean envoyerViaKannel(String numero, String message) {
        try {
            String url = kannelUrl
                + "?username=" + kannelUser
                + "&password=" + kannelPassword
                + "&to="       + encodeUrl(numero)
                + "&from="     + encodeUrl(kannelFrom)
                + "&text="     + encodeUrl(message)
                + "&charset=UTF-8"
                + "&coding=0";   // 0 = GSM7 (latin), 2 = UTF-16

            // RestClient Spring Framework 7 — API fluente
            String reponse = restClient.get()
                .uri(URI.create(url))
                .retrieve()
                .body(String.class);

            boolean ok = reponse != null && reponse.startsWith("0:");
            if (ok) {
                log.debug("[SMS/Kannel] Succès : {}", reponse.trim());
            } else {
                log.error("[SMS/Kannel] Échec : {}", reponse);
            }
            return ok;

        } catch (Exception e) {
            log.error("[SMS/Kannel] Erreur réseau : {}", e.getMessage());
            return false;
        }
    }

    // ── Envoi via modem USB avec jSerialComm + commandes AT ──────────────
    // Protocole AT-commands standard GSM (Hayes)
    private boolean envoyerViaModem(String numero, String message) {
        SerialPort port = SerialPort.getCommPort(modemPort);

        try {
            port.setComPortParameters(baudRate, 8, SerialPort.ONE_STOP_BIT, SerialPort.NO_PARITY);
            port.setComPortTimeouts(
                SerialPort.TIMEOUT_READ_SEMI_BLOCKING,
                3000, // readTimeout ms
                0
            );

            if (!port.openPort()) {
                log.error("[SMS/Modem] Impossible d'ouvrir le port {}", modemPort);
                return false;
            }

            // Initialisation du modem
            sendAt(port, "AT");           // Test connexion
            sendAt(port, "AT+CMGF=1");   // Mode texte (PDU=0, Texte=1)
            sendAt(port, "AT+CSCS=\"UTF-8\""); // Encodage

            // Envoi du message
            sendAt(port, "AT+CMGS=\"" + numero + "\"");

            // Corps du message suivi de Ctrl+Z (0x1A) = fin de message
            byte[] corps = (message + "\u001A").getBytes(StandardCharsets.UTF_8);
            port.writeBytes(corps, corps.length);

            Thread.sleep(3000); // Attendre la confirmation du modem

            log.debug("[SMS/Modem] Message envoyé à {}", masquer(numero));
            return true;

        } catch (Exception e) {
            log.error("[SMS/Modem] Erreur port {} : {}", modemPort, e.getMessage());
            return false;
        } finally {
            if (port.isOpen()) port.closePort();
        }
    }

    private void sendAt(SerialPort port, String commande) throws Exception {
        byte[] bytes = (commande + "\r\n").getBytes(StandardCharsets.US_ASCII);
        port.writeBytes(bytes, bytes.length);
        Thread.sleep(500); // Délai réponse modem
    }

    private String encodeUrl(String s) {
        return java.net.URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    /** Masque les 4 derniers chiffres pour les logs */
    private String masquer(String numero) {
        if (numero == null || numero.length() < 4) return "****";
        return numero.substring(0, numero.length() - 4) + "****";
    }

    public record ResultatEnvoi(int succes, int echecs) {
        public int total()          { return succes + echecs; }
        public boolean toutSucces() { return echecs == 0; }
    }
}
