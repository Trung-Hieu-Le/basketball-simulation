-- Rivalries (the basketball "derby"): a named group of teams with an intensity 1..10.
-- Any two teams that share a rivalry play their games with slightly more fouls and turnovers (see engine/MatchContext).
-- Deleting a rivalry or a team removes the membership rows only.
CREATE TABLE rivalries (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    intensity   INT          NOT NULL DEFAULT 5,
    description VARCHAR(255) NULL,
    CONSTRAINT uq_rivalries_name UNIQUE (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE rivalry_teams (
    rivalry_id BIGINT NOT NULL,
    team_id    BIGINT NOT NULL,
    PRIMARY KEY (rivalry_id, team_id),
    INDEX idx_rivalry_teams_team (team_id),
    CONSTRAINT fk_rt_rivalry FOREIGN KEY (rivalry_id) REFERENCES rivalries (id) ON DELETE CASCADE,
    CONSTRAINT fk_rt_team FOREIGN KEY (team_id) REFERENCES teams (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
