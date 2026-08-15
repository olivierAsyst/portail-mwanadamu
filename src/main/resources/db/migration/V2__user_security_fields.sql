-- ================================================================
-- V2__user_security_fields.sql
-- Champs sécurité utilisateurs
-- int → INTEGER | boolean → BOOLEAN | String → VARCHAR
-- ================================================================

ALTER TABLE utilisateurs
    -- String(100) → VARCHAR(100)
    ADD COLUMN IF NOT EXISTS nom_complet             VARCHAR(100),
    -- String(20) → VARCHAR(20)
    ADD COLUMN IF NOT EXISTS telephone               VARCHAR(20),
    -- boolean → BOOLEAN NOT NULL DEFAULT FALSE
    ADD COLUMN IF NOT EXISTS email_verifie           BOOLEAN     NOT NULL DEFAULT FALSE,
    -- int → INTEGER NOT NULL DEFAULT 0
    ADD COLUMN IF NOT EXISTS tentatives_echec        INTEGER     NOT NULL DEFAULT 0,
    -- boolean → BOOLEAN NOT NULL DEFAULT FALSE
    ADD COLUMN IF NOT EXISTS compte_verrouille       BOOLEAN     NOT NULL DEFAULT FALSE,
    -- LocalDateTime → TIMESTAMPTZ
    ADD COLUMN IF NOT EXISTS verrouille_le           TIMESTAMPTZ,
    -- String(36) → VARCHAR(36) UNIQUE
    ADD COLUMN IF NOT EXISTS reset_token             VARCHAR(36) UNIQUE,
    -- LocalDateTime → TIMESTAMPTZ
    ADD COLUMN IF NOT EXISTS reset_token_expire      TIMESTAMPTZ,
    -- String(36) → VARCHAR(36) UNIQUE
    ADD COLUMN IF NOT EXISTS verification_token      VARCHAR(36) UNIQUE,
    -- LocalDateTime → TIMESTAMPTZ
    ADD COLUMN IF NOT EXISTS derniere_connexion      TIMESTAMPTZ,
    -- String(45) → VARCHAR(45) — IPv6 max = 39 chars, on garde de la marge
    ADD COLUMN IF NOT EXISTS derniere_connexion_ip   VARCHAR(45);

-- Index partiels — uniquement si la valeur est non nulle
-- Évite d'indexer les millions de NULL (meilleures perfs)
CREATE INDEX IF NOT EXISTS idx_usr_reset_token
    ON utilisateurs(reset_token)
    WHERE reset_token IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_usr_verif_token
    ON utilisateurs(verification_token)
    WHERE verification_token IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_usr_verrouille
    ON utilisateurs(compte_verrouille)
    WHERE compte_verrouille = TRUE;

-- L'admin créé en V1 est validé directement (pas de vérification email)
UPDATE utilisateurs
   SET email_verifie = TRUE
 WHERE username = 'admin';