-- Guilds: a plain grouping of teams (no guild competition). A team belongs to at most one guild;
-- deleting a guild leaves its teams in place with no guild.
CREATE TABLE guilds (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    short_name  VARCHAR(10)  NOT NULL,
    description VARCHAR(255) NULL,
    CONSTRAINT uq_guilds_name UNIQUE (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

ALTER TABLE teams ADD COLUMN guild_id BIGINT NULL;
ALTER TABLE teams ADD CONSTRAINT fk_teams_guild FOREIGN KEY (guild_id) REFERENCES guilds (id) ON DELETE SET NULL;
