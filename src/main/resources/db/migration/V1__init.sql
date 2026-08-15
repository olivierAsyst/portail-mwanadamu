-- ================================================================
-- V1__init_portail_communautaire.sql
-- Portail Communautaire RDC Est
-- PostgreSQL 15+ | PostGIS 2024.1.0
-- Types : BigDecimal → NUMERIC(10,7) pour coordonnées GPS
-- ================================================================

CREATE EXTENSION IF NOT EXISTS postgis;
CREATE EXTENSION IF NOT EXISTS unaccent;
CREATE EXTENSION IF NOT EXISTS pg_trgm;

-- ════════════════════════════════════════════════════════════════
-- UTILISATEURS
-- ════════════════════════════════════════════════════════════════

CREATE TABLE utilisateurs (
    id          BIGSERIAL       PRIMARY KEY,
    username    VARCHAR(50)     NOT NULL UNIQUE,
    email       VARCHAR(150)    NOT NULL UNIQUE,
    password    VARCHAR(255)    NOT NULL,
    role        VARCHAR(30)     NOT NULL DEFAULT 'MEMBRE',
    actif       BOOLEAN         NOT NULL DEFAULT TRUE,
    zone        VARCHAR(100),
    cree_le     TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    modifie_le  TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_usr_role  ON utilisateurs(role);
CREATE INDEX idx_usr_actif ON utilisateurs(actif);

-- ════════════════════════════════════════════════════════════════
-- ANNUAIRE
-- BigDecimal → NUMERIC(10,7) pour latitude et longitude
-- ════════════════════════════════════════════════════════════════

CREATE TABLE annuaire_entrees (
    id          BIGSERIAL           PRIMARY KEY,
    slug        VARCHAR(200)        NOT NULL UNIQUE,
    nom         VARCHAR(200)        NOT NULL,
    categorie   VARCHAR(30)         NOT NULL,
    description VARCHAR(1000),
    adresse     VARCHAR(300),

    -- PostGIS — geometry pour les requêtes spatiales ST_DWithin, ST_Distance
    position    GEOMETRY(Point, 4326),
    -- BigDecimal(precision=10, scale=7) → NUMERIC(10,7)
    -- Précision : 7 décimales = ~1 cm sur le terrain
    latitude    NUMERIC(10, 7),
    longitude   NUMERIC(10, 7),

    telephone   VARCHAR(20),
    horaires    VARCHAR(200),
    zone_id     VARCHAR(100),
    quartier    VARCHAR(100),
    statut      VARCHAR(30)         NOT NULL DEFAULT 'EN_ATTENTE',
    verifie     BOOLEAN             NOT NULL DEFAULT FALSE,
    auteur_ref  VARCHAR(100),
    local_id    VARCHAR(36)         UNIQUE,
    cree_le     TIMESTAMPTZ         NOT NULL DEFAULT NOW(),
    modifie_le  TIMESTAMPTZ         NOT NULL DEFAULT NOW(),
    verifie_le  TIMESTAMPTZ
);

CREATE INDEX idx_ann_position  ON annuaire_entrees USING GIST(position);
CREATE INDEX idx_ann_statut    ON annuaire_entrees(statut);
CREATE INDEX idx_ann_zone      ON annuaire_entrees(zone_id);
CREATE INDEX idx_ann_categorie ON annuaire_entrees(categorie);
CREATE INDEX idx_ann_local_id  ON annuaire_entrees(local_id)
    WHERE local_id IS NOT NULL;
CREATE INDEX idx_ann_modifie   ON annuaire_entrees(modifie_le);

-- ════════════════════════════════════════════════════════════════
-- SIGNALEMENTS
-- BigDecimal → NUMERIC(10,7) pour latitude et longitude
-- ════════════════════════════════════════════════════════════════

CREATE TABLE signalements (
    id          BIGSERIAL           PRIMARY KEY,
    type        VARCHAR(30)         NOT NULL,
    titre       VARCHAR(300)        NOT NULL,
    description TEXT,

    -- PostGIS geometry
    position    GEOMETRY(Point, 4326),
    -- BigDecimal(precision=10, scale=7) → NUMERIC(10,7)
    latitude    NUMERIC(10, 7),
    longitude   NUMERIC(10, 7),

    zone_id     VARCHAR(100),
    statut      VARCHAR(30)         NOT NULL DEFAULT 'RECU',
    anonyme     BOOLEAN             NOT NULL DEFAULT TRUE,
    auteur_ref  VARCHAR(100),
    local_id    VARCHAR(36)         UNIQUE,
    cree_le     TIMESTAMPTZ         NOT NULL DEFAULT NOW(),
    modifie_le  TIMESTAMPTZ         NOT NULL DEFAULT NOW(),
    resolu_le   TIMESTAMPTZ
);

CREATE INDEX idx_sig_position  ON signalements USING GIST(position);
CREATE INDEX idx_sig_statut    ON signalements(statut);
CREATE INDEX idx_sig_zone      ON signalements(zone_id);
CREATE INDEX idx_sig_type      ON signalements(type);
CREATE INDEX idx_sig_local_id  ON signalements(local_id)
    WHERE local_id IS NOT NULL;
CREATE INDEX idx_sig_cree_le   ON signalements(cree_le);
CREATE INDEX idx_sig_modifie   ON signalements(modifie_le);

-- ════════════════════════════════════════════════════════════════
-- PHOTOS ET HISTORIQUE SIGNALEMENTS
-- ════════════════════════════════════════════════════════════════

CREATE TABLE signalement_photos (
    id              BIGSERIAL       PRIMARY KEY,
    signalement_id  BIGINT          NOT NULL
                        REFERENCES signalements(id) ON DELETE CASCADE,
    chemin_fichier  VARCHAR(500)    NOT NULL,
    -- Integer → INTEGER
    taille_ko       INTEGER,
    nom_original    VARCHAR(255),
    cree_le         TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_photos_sig_id ON signalement_photos(signalement_id);

CREATE TABLE signalement_historique (
    id              BIGSERIAL       PRIMARY KEY,
    signalement_id  BIGINT          NOT NULL
                        REFERENCES signalements(id) ON DELETE CASCADE,
    ancien_statut   VARCHAR(30),
    nouveau_statut  VARCHAR(30)     NOT NULL,
    commentaire     TEXT,
    modifie_par     VARCHAR(100),
    cree_le         TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_sigh_sig_id ON signalement_historique(signalement_id);
CREATE INDEX idx_sigh_date   ON signalement_historique(cree_le);

-- ════════════════════════════════════════════════════════════════
-- SMS
-- ════════════════════════════════════════════════════════════════

CREATE TABLE sms_logs (
    id          BIGSERIAL       PRIMARY KEY,
    numero      VARCHAR(20)     NOT NULL,
    message     TEXT            NOT NULL,
    statut      VARCHAR(20)     NOT NULL DEFAULT 'EN_ATTENTE',
    mode        VARCHAR(20),
    contexte    VARCHAR(100),
    erreur      TEXT,
    envoye_le   TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_sms_statut   ON sms_logs(statut);
CREATE INDEX idx_sms_date     ON sms_logs(envoye_le);

CREATE TABLE sms_abonnements (
    id          BIGSERIAL       PRIMARY KEY,
    numero      VARCHAR(20)     NOT NULL UNIQUE,
    zones       TEXT[],
    categories  TEXT[],
    actif       BOOLEAN         NOT NULL DEFAULT TRUE,
    cree_le     TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_sms_ab_actif ON sms_abonnements(actif);

-- ════════════════════════════════════════════════════════════════
-- TRIGGER — mise à jour automatique de modifie_le
-- ════════════════════════════════════════════════════════════════

CREATE OR REPLACE FUNCTION maj_modifie_le()
RETURNS TRIGGER AS $$
BEGIN
    NEW.modifie_le = NOW();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_ann_modifie_le
    BEFORE UPDATE ON annuaire_entrees
    FOR EACH ROW EXECUTE FUNCTION maj_modifie_le();

CREATE TRIGGER trg_sig_modifie_le
    BEFORE UPDATE ON signalements
    FOR EACH ROW EXECUTE FUNCTION maj_modifie_le();

CREATE TRIGGER trg_usr_modifie_le
    BEFORE UPDATE ON utilisateurs
    FOR EACH ROW EXECUTE FUNCTION maj_modifie_le();