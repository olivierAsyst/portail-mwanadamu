-- ================================================================
-- V4__add_zones.sql
-- Table zones géographiques Est RDC — hiérarchique
-- BigDecimal → NUMERIC(10,7) pour position du centre de zone
-- ================================================================

CREATE TABLE zones (
    id          VARCHAR(50)         PRIMARY KEY,
    nom         VARCHAR(150)        NOT NULL,
    -- Auto-référence pour hiérarchie Province → Territoire → Groupement
    parent_id   VARCHAR(50)         REFERENCES zones(id),
    -- int → INTEGER : 1=Province, 2=Territoire/Ville, 3=Groupement, 4=Village
    niveau      INTEGER             NOT NULL DEFAULT 1,

    -- Centre géographique de la zone pour centrer la carte Leaflet
    -- geometry → GEOMETRY(Point, 4326)
    position    GEOMETRY(Point, 4326),
    -- BigDecimal(precision=10, scale=7) → NUMERIC(10,7)
    latitude    NUMERIC(10, 7),
    longitude   NUMERIC(10, 7),

    -- boolean → BOOLEAN
    actif       BOOLEAN             NOT NULL DEFAULT TRUE,
    cree_le     TIMESTAMPTZ         NOT NULL DEFAULT NOW(),
    modifie_le  TIMESTAMPTZ         NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_zones_parent ON zones(parent_id);
CREATE INDEX idx_zones_niveau ON zones(niveau);
CREATE INDEX idx_zones_actif  ON zones(actif) WHERE actif = TRUE;
CREATE INDEX idx_zones_pos    ON zones USING GIST(position)
    WHERE position IS NOT NULL;

CREATE TRIGGER trg_zones_modifie_le
    BEFORE UPDATE ON zones
    FOR EACH ROW EXECUTE FUNCTION maj_modifie_le();

-- ── Données initiales — Province Sud-Kivu ────────────────────────
-- Niveau 1 : Provinces
INSERT INTO zones (id, nom, parent_id, niveau, latitude, longitude) VALUES
    ('sud-kivu',   'Sud-Kivu',   NULL, 1, -2.5000000, 28.8500000),
    ('maniema',    'Maniema',    NULL, 1, -3.5000000, 26.0000000),
    ('tanganyika', 'Tanganyika', NULL, 1, -6.0000000, 29.0000000);

-- Niveau 2 : Territoires et Villes
INSERT INTO zones (id, nom, parent_id, niveau, latitude, longitude) VALUES
    ('uvira',    'Territoire d''Uvira',    'sud-kivu', 2, -3.4000000, 29.1400000),
    ('fizi',     'Territoire de Fizi',     'sud-kivu', 2, -4.3000000, 29.0000000),
    ('mwenga',   'Territoire de Mwenga',   'sud-kivu', 2, -3.0000000, 28.4000000),
    ('shabunda', 'Territoire de Shabunda', 'sud-kivu', 2, -2.7000000, 27.3000000),
    ('kabare',   'Territoire de Kabare',   'sud-kivu', 2, -2.5000000, 28.8000000),
    ('walungu',  'Territoire de Walungu',  'sud-kivu', 2, -2.6000000, 28.7000000),
    ('idjwi',    'Territoire d''Idjwi',    'sud-kivu', 2, -2.1000000, 29.0500000),
    ('bukavu',   'Ville de Bukavu',        'sud-kivu', 2, -2.4980000, 28.8600000);

-- Niveau 3 : Groupements — Territoire d'Uvira
INSERT INTO zones (id, nom, parent_id, niveau, latitude, longitude) VALUES
    ('kalundu',   'Kalundu',   'uvira', 3, -3.4100000, 29.1350000),
    ('kimanga',   'Kimanga',   'uvira', 3, -3.3800000, 29.1200000),
    ('mulongwe',  'Mulongwe',  'uvira', 3, -3.5000000, 29.1000000),
    ('sange',     'Sange',     'uvira', 3, -3.5500000, 29.1500000),
    ('kavimvira', 'Kavimvira', 'uvira', 3, -3.4700000, 29.1600000),
    ('lemera',    'Lemera',    'uvira', 3, -3.5200000, 29.0800000),
    ('uvira-ctr', 'Centre Uvira', 'uvira', 3, -3.3950000, 29.1380000);

-- Niveau 3 : Groupements — Territoire de Fizi
INSERT INTO zones (id, nom, parent_id, niveau, latitude, longitude) VALUES
    ('baraka',    'Baraka',    'fizi', 3, -4.1100000, 29.0700000),
    ('minembwe',  'Minembwe',  'fizi', 3, -3.9300000, 28.7500000),
    ('ngandja',   'Ngandja',   'fizi', 3, -4.2000000, 29.0000000),
    ('lulenge',   'Lulenge',   'fizi', 3, -4.0500000, 29.1000000);

-- Niveau 3 : Communes — Ville de Bukavu
INSERT INTO zones (id, nom, parent_id, niveau, latitude, longitude) VALUES
    ('ibanda', 'Commune d''Ibanda', 'bukavu', 3, -2.4900000, 28.8500000),
    ('kadutu', 'Commune de Kadutu', 'bukavu', 3, -2.5100000, 28.8400000),
    ('bagira', 'Commune de Bagira', 'bukavu', 3, -2.5300000, 28.8600000);

-- ── FK sur les tables existantes ──────────────────────────────────
-- DEFERRABLE INITIALLY DEFERRED : ne bloque pas les inserts existants
-- La contrainte est vérifiée uniquement à la fin de la transaction

ALTER TABLE annuaire_entrees
    ADD CONSTRAINT fk_ann_zone
    FOREIGN KEY (zone_id) REFERENCES zones(id)
    DEFERRABLE INITIALLY DEFERRED;

ALTER TABLE signalements
    ADD CONSTRAINT fk_sig_zone
    FOREIGN KEY (zone_id) REFERENCES zones(id)
    DEFERRABLE INITIALLY DEFERRED;