-- Regular season: one row per scheduled game (double round-robin, home and away legs).
-- The seed and referee are fixed when the schedule is generated, so a played game can always be replayed
-- exactly (same seed + referee + season meta + team ratings => same match).
CREATE TABLE games (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    season_id    BIGINT      NOT NULL,
    round_no     INT         NOT NULL,
    home_team_id BIGINT      NOT NULL,
    away_team_id BIGINT      NOT NULL,
    referee_id   BIGINT      NOT NULL,
    seed         BIGINT      NOT NULL,
    status       VARCHAR(10) NOT NULL DEFAULT 'SCHEDULED',
    home_score   INT         NULL,
    away_score   INT         NULL,
    overtimes    INT         NULL,
    played_at    DATETIME    NULL,
    -- each ordered pair (home, away) meets once per season
    CONSTRAINT uq_game_pair UNIQUE (season_id, home_team_id, away_team_id),
    CONSTRAINT fk_game_season FOREIGN KEY (season_id) REFERENCES seasons (id) ON DELETE CASCADE,
    CONSTRAINT fk_game_home FOREIGN KEY (home_team_id) REFERENCES teams (id) ON DELETE RESTRICT,
    CONSTRAINT fk_game_away FOREIGN KEY (away_team_id) REFERENCES teams (id) ON DELETE RESTRICT,
    CONSTRAINT fk_game_referee FOREIGN KEY (referee_id) REFERENCES referees (id) ON DELETE RESTRICT,
    INDEX idx_games_season_round (season_id, round_no, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
