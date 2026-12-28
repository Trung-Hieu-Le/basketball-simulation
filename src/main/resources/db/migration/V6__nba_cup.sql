-- NBA Cup: group stage (each division is a group, single round-robin) + single-game knockout.
-- The knockout reuses the `series` table with phase 'CUP' and best_of = 1.
-- Cup games are separate from the regular season: they never count in the regular-season standings.
ALTER TABLE seasons
    ADD COLUMN cup_status VARCHAR(12) NOT NULL DEFAULT 'NOT_STARTED';

CREATE TABLE cup_games (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    season_id    BIGINT      NOT NULL,
    conference   VARCHAR(10) NOT NULL,
    division     INT         NOT NULL,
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
    CONSTRAINT uq_cup_game_pair UNIQUE (season_id, home_team_id, away_team_id),
    CONSTRAINT fk_cup_game_season FOREIGN KEY (season_id) REFERENCES seasons (id) ON DELETE CASCADE,
    CONSTRAINT fk_cup_game_home FOREIGN KEY (home_team_id) REFERENCES teams (id) ON DELETE RESTRICT,
    CONSTRAINT fk_cup_game_away FOREIGN KEY (away_team_id) REFERENCES teams (id) ON DELETE RESTRICT,
    CONSTRAINT fk_cup_game_referee FOREIGN KEY (referee_id) REFERENCES referees (id) ON DELETE RESTRICT,
    INDEX idx_cup_games_season_round (season_id, round_no, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
