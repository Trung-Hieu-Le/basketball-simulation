-- Guilds become many to many (like football): a team can be in several guilds. Still no guild competition:
-- guilds only group teams so their combined results can be compared.
CREATE TABLE guild_teams (
    guild_id BIGINT NOT NULL,
    team_id  BIGINT NOT NULL,
    PRIMARY KEY (guild_id, team_id),
    KEY idx_guild_teams_team (team_id),
    CONSTRAINT fk_gt_guild FOREIGN KEY (guild_id) REFERENCES guilds (id) ON DELETE CASCADE,
    CONSTRAINT fk_gt_team FOREIGN KEY (team_id) REFERENCES teams (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

INSERT INTO guild_teams (guild_id, team_id) SELECT guild_id, id FROM teams WHERE guild_id IS NOT NULL;

ALTER TABLE teams DROP FOREIGN KEY fk_teams_guild;
ALTER TABLE teams DROP COLUMN guild_id;
