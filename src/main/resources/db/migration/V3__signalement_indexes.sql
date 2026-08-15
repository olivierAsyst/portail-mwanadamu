-- ================================================================
-- V3__signalement_indexes.sql
-- Index composites pour les filtres admin fréquents
-- ================================================================

-- Filtre admin : statut + type (ex: tous les RECU de type ROUTE)
CREATE INDEX IF NOT EXISTS idx_sig_type_statut
    ON signalements(type, statut);

-- Filtre admin : zone + statut (ex: tous les EN_TRAITEMENT à Uvira)
CREATE INDEX IF NOT EXISTS idx_sig_zone_statut
    ON signalements(zone_id, statut);

-- Filtre annuaire : statut + zone
CREATE INDEX IF NOT EXISTS idx_ann_statut_zone
    ON annuaire_entrees(statut, zone_id);

-- Filtre annuaire : statut + categorie
CREATE INDEX IF NOT EXISTS idx_ann_statut_cat
    ON annuaire_entrees(statut, categorie);

-- Index sur resolu_le — partiel car souvent NULL
CREATE INDEX IF NOT EXISTS idx_sig_resolu_le
    ON signalements(resolu_le)
    WHERE resolu_le IS NOT NULL;

-- Index sur verifie_le — partiel
CREATE INDEX IF NOT EXISTS idx_ann_verifie_le
    ON annuaire_entrees(verifie_le)
    WHERE verifie_le IS NOT NULL;

-- Commentaires de documentation
COMMENT ON TABLE signalements IS
    'Signalements citoyens géolocalisés — Est RDC | latitude/longitude : NUMERIC(10,7) = BigDecimal Java';
COMMENT ON TABLE annuaire_entrees IS
    'Annuaire participatif local — Est RDC | latitude/longitude : NUMERIC(10,7) = BigDecimal Java';
COMMENT ON COLUMN signalements.latitude IS
    'BigDecimal(precision=10,scale=7) — 7 décimales = précision ~1 cm sur le terrain';
COMMENT ON COLUMN annuaire_entrees.latitude IS
    'BigDecimal(precision=10,scale=7) — 7 décimales = précision ~1 cm sur le terrain';