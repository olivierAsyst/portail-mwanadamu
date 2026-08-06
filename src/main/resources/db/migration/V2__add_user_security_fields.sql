-- ================================================================
-- V2__add_user_security_fields.sql
-- Ajout des champs sécurité manquants dans la table utilisateurs
-- (tentatives d'échec, verrouillage, reset token, vérification email)
-- ================================================================

ALTER TABLE utilisateurs
    ADD COLUMN IF NOT EXISTS nom_complet             VARCHAR(100),
    ADD COLUMN IF NOT EXISTS telephone               VARCHAR(20),
    ADD COLUMN IF NOT EXISTS email_verifie           BOOLEAN     NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS tentatives_echec        INTEGER     NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS compte_verrouille       BOOLEAN     NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS verrouille_le           TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS reset_token             VARCHAR(36) UNIQUE,
    ADD COLUMN IF NOT EXISTS reset_token_expire      TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS verification_token      VARCHAR(36) UNIQUE,
    ADD COLUMN IF NOT EXISTS derniere_connexion      TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS derniere_connexion_ip   VARCHAR(45);

-- Index pour les lookups fréquents
CREATE INDEX IF NOT EXISTS idx_usr_reset_token       ON utilisateurs(reset_token)       WHERE reset_token IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_usr_verif_token       ON utilisateurs(verification_token) WHERE verification_token IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_usr_verrouille        ON utilisateurs(compte_verrouille) WHERE compte_verrouille = TRUE;

-- L'utilisateur admin créé en V1 est validé directement
UPDATE utilisateurs
   SET email_verifie = TRUE
 WHERE username = 'admin';

-- Trigger mis à jour modifie_le (déjà créé en V1, s'applique aussi aux nouveaux champs)
-- Aucun changement nécessaire — la fonction maj_modifie_le() est déjà en place.
