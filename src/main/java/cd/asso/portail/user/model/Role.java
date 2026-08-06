package cd.asso.portail.user.model;

/**
 * Rôles du système — hiérarchie stricte.
 *
 *  ADMIN       → accès total (CRUD, modération, SMS, gestion users)
 *  MODERATEUR  → modération annuaire + signalements, envoi SMS
 *  MEMBRE      → soumettre entrées + signalements, lire l'annuaire
 *  LECTEUR     → lecture seule de l'annuaire public
 */
public enum Role {

    ADMIN("Administrateur"),
    MODERATEUR("Modérateur"),
    MEMBRE("Membre"),
    LECTEUR("Lecteur");

    private final String libelle;

    Role(String libelle) { this.libelle = libelle; }

    public String getLibelle() { return libelle; }

    /** Un rôle peut-il modérer ? */
    public boolean peutModerer() {
        return this == ADMIN || this == MODERATEUR;
    }

    /** Un rôle peut-il administrer (gérer les users) ? */
    public boolean peutAdministrer() {
        return this == ADMIN;
    }
}
