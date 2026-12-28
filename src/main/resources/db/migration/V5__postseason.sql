-- Postseason: Play-In (single games) and Playoffs (best-of-7), both modelled as "series".
-- A series of length 1 is a Play-In game. Later-round series exist from the start with empty team slots
-- that are filled as earlier series finish. seasons.status gets new values (REGULAR_COMPLETE, PLAY_IN, PLAYOFFS),
-- the column is VARCHAR(20) so no schema change is needed for that.
-- Before this migration COMPLETED meant "regular season finished"; that is now REGULAR_COMPLETE (COMPLETED = the
-- Finals are done). Seasons that already finished their regular season keep working: the postseason can be started.
UPDATE seasons SET status = 'REGULAR_COMPLETE' WHERE status = 'COMPLETED';

CREATE TABLE series (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    season_id          BIGINT      NOT NULL,
    phase              VARCHAR(10) NOT NULL,   -- PLAY_IN / PLAYOFFS
    conference         VARCHAR(10) NULL,       -- NULL = the Finals (East champion vs West champion)
    round_no           INT         NOT NULL,
    slot               INT         NOT NULL,   -- position in the round, 1-based
    best_of            INT         NOT NULL,
    team_a_id          BIGINT      NULL,
    seed_a             INT         NULL,
    team_b_id          BIGINT      NULL,
    seed_b             INT         NULL,
    home_court_team_id BIGINT      NULL,
    wins_a             INT         NOT NULL DEFAULT 0,
    wins_b             INT         NOT NULL DEFAULT 0,
    winner_team_id     BIGINT      NULL,
    CONSTRAINT uq_series_slot UNIQUE (season_id, phase, conference, round_no, slot),
    CONSTRAINT fk_series_season FOREIGN KEY (season_id) REFERENCES seasons (id) ON DELETE CASCADE,
    CONSTRAINT fk_series_a FOREIGN KEY (team_a_id) REFERENCES teams (id) ON DELETE RESTRICT,
    CONSTRAINT fk_series_b FOREIGN KEY (team_b_id) REFERENCES teams (id) ON DELETE RESTRICT,
    CONSTRAINT fk_series_home FOREIGN KEY (home_court_team_id) REFERENCES teams (id) ON DELETE RESTRICT,
    CONSTRAINT fk_series_winner FOREIGN KEY (winner_team_id) REFERENCES teams (id) ON DELETE RESTRICT
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- Referee and seed are fixed when a game is created, so every game can be replayed exactly (like regular games).
CREATE TABLE series_games (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    series_id    BIGINT      NOT NULL,
    game_no      INT         NOT NULL,
    home_team_id BIGINT      NOT NULL,
    away_team_id BIGINT      NOT NULL,
    referee_id   BIGINT      NOT NULL,
    seed         BIGINT      NOT NULL,
    status       VARCHAR(10) NOT NULL DEFAULT 'SCHEDULED',
    home_score   INT         NULL,
    away_score   INT         NULL,
    overtimes    INT         NULL,
    played_at    DATETIME    NULL,
    CONSTRAINT uq_series_game UNIQUE (series_id, game_no),
    CONSTRAINT fk_sg_series FOREIGN KEY (series_id) REFERENCES series (id) ON DELETE CASCADE,
    CONSTRAINT fk_sg_home FOREIGN KEY (home_team_id) REFERENCES teams (id) ON DELETE RESTRICT,
    CONSTRAINT fk_sg_away FOREIGN KEY (away_team_id) REFERENCES teams (id) ON DELETE RESTRICT,
    CONSTRAINT fk_sg_referee FOREIGN KEY (referee_id) REFERENCES referees (id) ON DELETE RESTRICT
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
