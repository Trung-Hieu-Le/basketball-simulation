CREATE TABLE regions (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    short_name  VARCHAR(10)  NOT NULL,
    description VARCHAR(255) NULL,
    CONSTRAINT uq_regions_name UNIQUE (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- Team-level model: no players. Each stat is 1..100 (50 = league average).
CREATE TABLE teams (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    name               VARCHAR(100) NOT NULL,
    short_name         VARCHAR(10)  NOT NULL,
    region_id          BIGINT       NULL,
    color_1            VARCHAR(7)   NOT NULL DEFAULT '#1f2937',
    color_2            VARCHAR(7)   NOT NULL DEFAULT '#f9fafb',
    inside_scoring     INT NOT NULL DEFAULT 50,
    outside_shooting   INT NOT NULL DEFAULT 50,
    playmaking         INT NOT NULL DEFAULT 50,
    ball_security      INT NOT NULL DEFAULT 50,
    rebounding         INT NOT NULL DEFAULT 50,
    perimeter_defense  INT NOT NULL DEFAULT 50,
    interior_defense   INT NOT NULL DEFAULT 50,
    discipline         INT NOT NULL DEFAULT 50,
    CONSTRAINT uq_teams_name UNIQUE (name),
    CONSTRAINT fk_teams_region FOREIGN KEY (region_id) REFERENCES regions (id) ON DELETE SET NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- One representative referee per match. Each stat is 0..10 (5 = neutral).
CREATE TABLE referees (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    name                VARCHAR(100) NOT NULL,
    strictness          INT NOT NULL DEFAULT 5,
    advantage           INT NOT NULL DEFAULT 5,
    consistency         INT NOT NULL DEFAULT 5,
    technical_tendency  INT NOT NULL DEFAULT 5,
    CONSTRAINT uq_referees_name UNIQUE (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE seasons (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    season_number INT          NOT NULL,
    name          VARCHAR(100) NOT NULL,
    team_count    INT          NOT NULL,
    status        VARCHAR(20)  NOT NULL,
    created_at    DATETIME     NOT NULL,
    CONSTRAINT uq_seasons_number UNIQUE (season_number)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 2 conferences x 3 divisions; team_count is always a multiple of 6.
CREATE TABLE season_teams (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    season_id  BIGINT      NOT NULL,
    team_id    BIGINT      NOT NULL,
    conference VARCHAR(10) NOT NULL,
    division   INT         NOT NULL,
    CONSTRAINT uq_season_team UNIQUE (season_id, team_id),
    CONSTRAINT fk_st_season FOREIGN KEY (season_id) REFERENCES seasons (id) ON DELETE CASCADE,
    CONSTRAINT fk_st_team FOREIGN KEY (team_id) REFERENCES teams (id) ON DELETE RESTRICT
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
