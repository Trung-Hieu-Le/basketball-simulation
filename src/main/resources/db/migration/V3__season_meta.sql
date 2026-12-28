-- Season meta: the style of play favoured for the whole season (see engine/SeasonMeta).
-- Existing seasons keep the neutral meta, so their behaviour does not change.
ALTER TABLE seasons
    ADD COLUMN meta VARCHAR(32) NOT NULL DEFAULT 'BALANCED' AFTER team_count;
