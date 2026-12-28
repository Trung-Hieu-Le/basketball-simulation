-- Season types (LEAGUE / CUP), ELO, soft delete of teams and referees, 4 conferences.
-- Old season data is test data and is dropped (V1-V11 stay untouched): the structure changes from
-- 2 conferences to 4 (EAST, WEST, NORTH, SOUTH), each with 3 divisions, and a season is either a LEAGUE or a CUP.
DELETE FROM series_games;
DELETE FROM series;
DELETE FROM cup_games;
DELETE FROM games;
DELETE FROM season_teams;
DELETE FROM seasons;

ALTER TABLE seasons
    ADD COLUMN type VARCHAR(10) NOT NULL DEFAULT 'LEAGUE' AFTER season_number;

-- ELO of a team (rating used to deal teams into conferences/divisions; never used by the match engine)
ALTER TABLE teams ADD COLUMN elo INT NOT NULL DEFAULT 1000;
ALTER TABLE teams ADD COLUMN deleted_at TIMESTAMP NULL DEFAULT NULL;

ALTER TABLE referees
    ADD COLUMN deleted_at TIMESTAMP NULL DEFAULT NULL;

-- Bracket stage of a series: CONFERENCE (Play-In and conference rounds), SEMI (cross-conference semifinals),
-- FINAL, THIRD (single third-place game). Old rows were deleted above, so the default is only for new inserts.
ALTER TABLE series
    ADD COLUMN stage VARCHAR(12) NOT NULL DEFAULT 'CONFERENCE' AFTER conference;
