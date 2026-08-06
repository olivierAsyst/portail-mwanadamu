-- ================================================================
-- V1__init_portail_communautaire.sql
-- Migration initiale Flyway — Portail Communautaire RDC Est
-- PostgreSQL 15+ | PostGIS 2024.1.0
-- Exécuté UNE SEULE FOIS au premier démarrage de l'application
-- ================================================================

-- ── Extensions PostgreSQL ─────────────────────────────────────
-- Prérequis VPS : apt install postgresql-15-postgis-3

CREATE EXTENSION IF NOT EXISTS postgis;
CREATE EXTENSION IF NOT EXISTS unaccent;  -- Recherche sans accents
CREATE EXTENSION IF NOT EXISTS pg_trgm;  -- Recherche trigramme (LIKE rapide)

-- ================================================================
-- UTILISATEURS ET AUTHENTIFICATION
-- ================================================================

CREATE TABLE utilisateurs (
    id          BIGSERIAL       PRIMARY KEY,
    username    VARCHAR(50)     NOT NULL UNIQUE,
    email       VARCHAR(150)    NOT NULL UNIQUE,
    password    VARCHAR(255)    NOT NULL,      -- BCrypt hash
    role        VARCHAR(30)     NOT NULL DEFAULT 'MEMBRE',
    -- Rôles : ADMIN | MODERATEUR | MEMBRE | LECTEUR
    actif       BOOLEAN         NOT NULL DEFAULT TRUE,
    zone        VARCHAR(100),
    cree_le     TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    modifie_le  TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_utilisateurs_role  ON utilisateurs(role);
CREATE INDEX idx_utilisateurs_actif ON utilisateurs(actif);

-- ================================================================
-- ZONES GÉOGRAPHIQUES (référentiel)
-- ================================================================

CREATE TABLE zones (
    id          VARCHAR(50)     PRIMARY KEY,   -- 'uvira', 'baraka', 'fizi'
    nom         VARCHAR(150)    NOT NULL,
    parent_id   VARCHAR(50)     REFERENCES zones(id),
    niveau      INTEGER         NOT NULL DEFAULT 1,
    -- 1=Province, 2=Territoire, 3=Groupement, 4=Village
    position    GEOMETRY(Point, 4326),
    actif       BOOLEAN         NOT NULL DEFAULT TRUE
);

-- Données initiales — Est RDC
INSERT INTO zones (id, nom, parent_id, niveau) VALUES
    ('sud-kivu',   'Sud-Kivu',              NULL,        1),
    ('uvira',      'Territoire d''Uvira',   'sud-kivu',  2),
    ('fizi',       'Territoire de Fizi',    'sud-kivu',  2),
    ('baraka',     'Baraka',                'fizi',      3),
    ('minembwe',   'Minembwe',              'fizi',      3),
    ('bukavu',     'Ville de Bukavu',       'sud-kivu',  2),
    ('idjwi',      'Île d''Idjwi',          'sud-kivu',  2);

-- ================================================================
-- ANNUAIRE PARTICIPATIF
-- ================================================================

CREATE TABLE annuaire_entrees (
    id          BIGSERIAL       PRIMARY KEY,
    slug        VARCHAR(200)    NOT NULL UNIQUE,
    nom         VARCHAR(200)    NOT NULL,
    categorie   VARCHAR(30)     NOT NULL,
    -- SANTE | EDUCATION | EAU | ALIMENTATION | COMMERCE | TRANSPORT
    -- ADMINISTRATION | CULTE | JEUNESSE | SECURITE | AUTRE
    description VARCHAR(1000),
    adresse     VARCHAR(300),

    -- Coordonnées PostGIS — type geometry(Point, 4326) WGS84
    position    GEOMETRY(Point, 4326),
    latitude    NUMERIC(10, 7),   -- Copie rapide sans désérialiser PostGIS
    longitude   NUMERIC(10, 7),

    telephone   VARCHAR(20),
    horaires    VARCHAR(200),
    zone_id     VARCHAR(100),
    quartier    VARCHAR(100),

    statut      VARCHAR(30)     NOT NULL DEFAULT 'EN_ATTENTE',
    -- EN_ATTENTE | APPROUVE | REJETE | ARCHIVE
    verifie     BOOLEAN         NOT NULL DEFAULT FALSE,
    auteur_ref  VARCHAR(100),
    local_id    VARCHAR(36)     UNIQUE,   -- UUID PWA hors-ligne (déduplication)

    cree_le     TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    modifie_le  TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    verifie_le  TIMESTAMPTZ
);

-- Index standard
CREATE INDEX idx_ann_categorie  ON annuaire_entrees(categorie);
CREATE INDEX idx_ann_zone       ON annuaire_entrees(zone_id);
CREATE INDEX idx_ann_statut     ON annuaire_entrees(statut);
CREATE INDEX idx_ann_verifie    ON annuaire_entrees(verifie);
CREATE INDEX idx_ann_modifie    ON annuaire_entrees(modifie_le);

-- Index spatial PostGIS — accélère les requêtes ST_DWithin
CREATE INDEX idx_ann_position   ON annuaire_entrees USING GIST(position);

-- Index recherche texte trigramme (unaccent + pg_trgm)
--CREATE INDEX idx_ann_nom_trgm ON annuaire_entrees
--    USING GIN(to_tsvector('french', unaccent(nom)));

-- ================================================================
-- SIGNALEMENTS CITOYENS
-- ================================================================

CREATE TABLE signalements (
    id          BIGSERIAL       PRIMARY KEY,
    type        VARCHAR(30)     NOT NULL,
    -- ROUTE | EAU | SECURITE | SANTE | EDUCATION | ENVIRONNEMENT | AUTRE
    titre       VARCHAR(300)    NOT NULL,
    description TEXT,

    position    GEOMETRY(Point, 4326),
    latitude    NUMERIC(10, 7),
    longitude   NUMERIC(10, 7),
    zone_id     VARCHAR(100),

    statut      VARCHAR(30)     NOT NULL DEFAULT 'RECU',
    -- RECU | EN_TRAITEMENT | RESOLU | FERME
    anonyme     BOOLEAN         NOT NULL DEFAULT TRUE,
    auteur_ref  VARCHAR(100),
    local_id    VARCHAR(36)     UNIQUE,   -- UUID PWA hors-ligne

    cree_le     TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    modifie_le  TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    resolu_le   TIMESTAMPTZ
);

CREATE INDEX idx_sig_type    ON signalements(type);
CREATE INDEX idx_sig_statut  ON signalements(statut);
CREATE INDEX idx_sig_zone    ON signalements(zone_id);
CREATE INDEX idx_sig_position ON signalements USING GIST(position);

-- Historique des changements de statut
CREATE TABLE signalement_historique (
    id              BIGSERIAL   PRIMARY KEY,
    signalement_id  BIGINT      NOT NULL REFERENCES signalements(id) ON DELETE CASCADE,
    ancien_statut   VARCHAR(30),
    nouveau_statut  VARCHAR(30) NOT NULL,
    commentaire     TEXT,
    modifie_par     BIGINT      REFERENCES utilisateurs(id),
    cree_le         TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_sigh_sig_id ON signalement_historique(signalement_id);

-- Photos des signalements
CREATE TABLE signalement_photos (
    id              BIGSERIAL   PRIMARY KEY,
    signalement_id  BIGINT      NOT NULL REFERENCES signalements(id) ON DELETE CASCADE,
    chemin_fichier  VARCHAR(500) NOT NULL,
    taille_ko       INTEGER,
    cree_le         TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ================================================================
-- SMS — LOGS ET ABONNEMENTS
-- ================================================================

CREATE TABLE sms_logs (
    id          BIGSERIAL       PRIMARY KEY,
    numero      VARCHAR(20)     NOT NULL,
    message     TEXT            NOT NULL,
    statut      VARCHAR(20)     NOT NULL DEFAULT 'EN_ATTENTE',
    -- EN_ATTENTE | ENVOYE | ECHEC
    mode        VARCHAR(20),               -- KANNEL | MODEM
    contexte    VARCHAR(100),              -- 'ALERTE_SIGNALEMENT', 'BULLETIN', etc.
    erreur      TEXT,
    envoye_le   TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_sms_statut ON sms_logs(statut);
CREATE INDEX idx_sms_date   ON sms_logs(envoye_le);

CREATE TABLE sms_abonnements (
    id          BIGSERIAL       PRIMARY KEY,
    numero      VARCHAR(20)     NOT NULL UNIQUE,
    zones       TEXT[],                     -- Tableau de zone_id
    categories  TEXT[],                     -- Types d'alertes souhaitées
    actif       BOOLEAN         NOT NULL DEFAULT TRUE,
    cree_le     TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

-- ================================================================
-- TRIGGER : mise à jour automatique de modifie_le
-- ================================================================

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

-- ================================================================
-- DONNÉES INITIALES — utilisateur admin
-- Password : Admin1234! (BCrypt strength=12)
-- CHANGER EN PRODUCTION !
-- ================================================================

INSERT INTO utilisateurs (username, email, password, role) VALUES
    ('admin',
     'admin@ton-association.cd',
     '$2a$12$LQv3c1yqBWVHxkd0LHAkCOYz6TtxMQJqhN8/LewFXKKbHaJWaUhZi',
     'ADMIN');

-- Données de démonstration annuaire (décommenter en dev)
/*
INSERT INTO annuaire_entrees
    (slug, nom, categorie, zone_id, adresse, telephone, statut, verifie)
VALUES
    ('pharmacie-du-centre-uvira',    'Pharmacie du Centre',       'SANTE',       'uvira',   'Avenue Uvira, Quartier Kalundu', '+243 970 000 001', 'APPROUVE', TRUE),
    ('ecole-primaire-baraka',        'École Primaire Baraka',     'EDUCATION',   'baraka',  'Quartier Central, Baraka',       '+243 970 000 002', 'APPROUVE', TRUE),
    ('source-eau-minembwe',          'Source d''Eau Minembwe',    'EAU',         'minembwe','Route de Minembwe km 3',         NULL,               'APPROUVE', FALSE),
    ('hopital-general-bukavu',       'Hôpital Général de Bukavu', 'SANTE',       'bukavu',  'Avenue Patrice Lumumba',         '+243 970 000 003', 'APPROUVE', TRUE);
*/
