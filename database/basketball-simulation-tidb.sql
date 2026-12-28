-- Basketball Simulation - standalone schema + sample data for TiDB Cloud (MySQL-compatible).
-- Equivalent to Flyway migrations V1..V9 flattened into one script (a fresh database at the latest version).
--
-- Import:
--   mysql --comments -u <user> -h <host> -P 4000 -p <db> < basketball-simulation-tidb.sql
--   (TiDB Cloud needs TLS: add --ssl-mode=VERIFY_IDENTITY --ssl-ca=<ca file> if your client requires it.)
--
-- IMPORTANT: this script creates the tables itself, so start the app with Flyway DISABLED
--   (env SPRING_FLYWAY_ENABLED=false). Otherwise Flyway finds no history table and tries to run V1 again.
--   Alternatively let Flyway build the schema on an EMPTY database and skip this file (see README).
--
-- Notes:
--   * Foreign keys are declared, but TiDB enforces them only from v8.5 (GA); earlier versions parse and ignore them.
--   * AUTO_INCREMENT / keys are inline (TiDB rejects ALTER ... MODIFY AUTO_INCREMENT); no `AFTER` clauses.
--   * Unverified on a real TiDB cluster - not run here (no database available).
-- No secrets in this file. Sample data is fictional.

SET NAMES utf8mb4;

-- ---------------------------------------------------------------- regions
CREATE TABLE `regions` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(100) NOT NULL,
  `short_name` VARCHAR(10) NOT NULL,
  `description` VARCHAR(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_regions_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------- guilds (plain grouping of teams, V7)
CREATE TABLE `guilds` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(100) NOT NULL,
  `short_name` VARCHAR(10) NOT NULL,
  `description` VARCHAR(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_guilds_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------- teams (team-level model, stats 1..100)
CREATE TABLE `teams` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(100) NOT NULL,
  `short_name` VARCHAR(10) NOT NULL,
  `region_id` BIGINT DEFAULT NULL,
  `guild_id` BIGINT DEFAULT NULL,
  `color_1` VARCHAR(7) NOT NULL DEFAULT '#1f2937',
  `color_2` VARCHAR(7) NOT NULL DEFAULT '#f9fafb',
  `color_3` VARCHAR(7) NOT NULL DEFAULT '#ffffff',
  `shirt_type` VARCHAR(30) NOT NULL DEFAULT 'GRADIENT',
  `inside_scoring` INT NOT NULL DEFAULT 50,
  `outside_shooting` INT NOT NULL DEFAULT 50,
  `playmaking` INT NOT NULL DEFAULT 50,
  `ball_security` INT NOT NULL DEFAULT 50,
  `rebounding` INT NOT NULL DEFAULT 50,
  `perimeter_defense` INT NOT NULL DEFAULT 50,
  `interior_defense` INT NOT NULL DEFAULT 50,
  `discipline` INT NOT NULL DEFAULT 50,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_teams_name` (`name`),
  KEY `fk_teams_region` (`region_id`),
  KEY `fk_teams_guild` (`guild_id`),
  CONSTRAINT `fk_teams_region` FOREIGN KEY (`region_id`) REFERENCES `regions` (`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_teams_guild` FOREIGN KEY (`guild_id`) REFERENCES `guilds` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------- referees (stats 0..10)
CREATE TABLE `referees` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(100) NOT NULL,
  `color_1` VARCHAR(7) NOT NULL DEFAULT '#000000',
  `color_2` VARCHAR(7) NOT NULL DEFAULT '#ffffff',
  `color_3` VARCHAR(7) NOT NULL DEFAULT '#ffffff',
  `shirt_type` VARCHAR(30) NOT NULL DEFAULT 'SOLID',
  `strictness` INT NOT NULL DEFAULT 5,
  `advantage` INT NOT NULL DEFAULT 5,
  `consistency` INT NOT NULL DEFAULT 5,
  `technical_tendency` INT NOT NULL DEFAULT 5,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_referees_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------- seasons (V1 + meta V3 + cup_status V6)
CREATE TABLE `seasons` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `season_number` INT NOT NULL,
  `name` VARCHAR(100) NOT NULL,
  `team_count` INT NOT NULL,
  `meta` VARCHAR(32) NOT NULL DEFAULT 'BALANCED',
  `status` VARCHAR(20) NOT NULL,
  `created_at` DATETIME NOT NULL,
  `cup_status` VARCHAR(12) NOT NULL DEFAULT 'NOT_STARTED',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_seasons_number` (`season_number`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 2 conferences x 3 divisions; team_count is always a multiple of 6.
CREATE TABLE `season_teams` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `season_id` BIGINT NOT NULL,
  `team_id` BIGINT NOT NULL,
  `conference` VARCHAR(10) NOT NULL,
  `division` INT NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_season_team` (`season_id`, `team_id`),
  KEY `fk_st_team` (`team_id`),
  CONSTRAINT `fk_st_season` FOREIGN KEY (`season_id`) REFERENCES `seasons` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_st_team` FOREIGN KEY (`team_id`) REFERENCES `teams` (`id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------- games (regular season, V4)
CREATE TABLE `games` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `season_id` BIGINT NOT NULL,
  `round_no` INT NOT NULL,
  `home_team_id` BIGINT NOT NULL,
  `away_team_id` BIGINT NOT NULL,
  `referee_id` BIGINT NOT NULL,
  `seed` BIGINT NOT NULL,
  `status` VARCHAR(10) NOT NULL DEFAULT 'SCHEDULED',
  `home_score` INT DEFAULT NULL,
  `away_score` INT DEFAULT NULL,
  `overtimes` INT DEFAULT NULL,
  `played_at` DATETIME DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_game_pair` (`season_id`, `home_team_id`, `away_team_id`),
  KEY `idx_games_season_round` (`season_id`, `round_no`, `status`),
  KEY `fk_game_home` (`home_team_id`),
  KEY `fk_game_away` (`away_team_id`),
  KEY `fk_game_referee` (`referee_id`),
  CONSTRAINT `fk_game_season` FOREIGN KEY (`season_id`) REFERENCES `seasons` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_game_home` FOREIGN KEY (`home_team_id`) REFERENCES `teams` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_game_away` FOREIGN KEY (`away_team_id`) REFERENCES `teams` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_game_referee` FOREIGN KEY (`referee_id`) REFERENCES `referees` (`id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------- cup_games (NBA Cup group stage, V6)
CREATE TABLE `cup_games` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `season_id` BIGINT NOT NULL,
  `conference` VARCHAR(10) NOT NULL,
  `division` INT NOT NULL,
  `round_no` INT NOT NULL,
  `home_team_id` BIGINT NOT NULL,
  `away_team_id` BIGINT NOT NULL,
  `referee_id` BIGINT NOT NULL,
  `seed` BIGINT NOT NULL,
  `status` VARCHAR(10) NOT NULL DEFAULT 'SCHEDULED',
  `home_score` INT DEFAULT NULL,
  `away_score` INT DEFAULT NULL,
  `overtimes` INT DEFAULT NULL,
  `played_at` DATETIME DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_cup_game_pair` (`season_id`, `home_team_id`, `away_team_id`),
  KEY `idx_cup_games_season_round` (`season_id`, `round_no`, `status`),
  KEY `fk_cup_game_home` (`home_team_id`),
  KEY `fk_cup_game_away` (`away_team_id`),
  KEY `fk_cup_game_referee` (`referee_id`),
  CONSTRAINT `fk_cup_game_season` FOREIGN KEY (`season_id`) REFERENCES `seasons` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_cup_game_home` FOREIGN KEY (`home_team_id`) REFERENCES `teams` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_cup_game_away` FOREIGN KEY (`away_team_id`) REFERENCES `teams` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_cup_game_referee` FOREIGN KEY (`referee_id`) REFERENCES `referees` (`id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------- series (Play-In / Playoffs / Cup knockout, V5)
CREATE TABLE `series` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `season_id` BIGINT NOT NULL,
  `phase` VARCHAR(10) NOT NULL,
  `conference` VARCHAR(10) DEFAULT NULL,
  `round_no` INT NOT NULL,
  `slot` INT NOT NULL,
  `best_of` INT NOT NULL,
  `team_a_id` BIGINT DEFAULT NULL,
  `seed_a` INT DEFAULT NULL,
  `team_b_id` BIGINT DEFAULT NULL,
  `seed_b` INT DEFAULT NULL,
  `home_court_team_id` BIGINT DEFAULT NULL,
  `wins_a` INT NOT NULL DEFAULT 0,
  `wins_b` INT NOT NULL DEFAULT 0,
  `winner_team_id` BIGINT DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_series_slot` (`season_id`, `phase`, `conference`, `round_no`, `slot`),
  KEY `fk_series_a` (`team_a_id`),
  KEY `fk_series_b` (`team_b_id`),
  KEY `fk_series_home` (`home_court_team_id`),
  KEY `fk_series_winner` (`winner_team_id`),
  CONSTRAINT `fk_series_season` FOREIGN KEY (`season_id`) REFERENCES `seasons` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_series_a` FOREIGN KEY (`team_a_id`) REFERENCES `teams` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_series_b` FOREIGN KEY (`team_b_id`) REFERENCES `teams` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_series_home` FOREIGN KEY (`home_court_team_id`) REFERENCES `teams` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_series_winner` FOREIGN KEY (`winner_team_id`) REFERENCES `teams` (`id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `series_games` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `series_id` BIGINT NOT NULL,
  `game_no` INT NOT NULL,
  `home_team_id` BIGINT NOT NULL,
  `away_team_id` BIGINT NOT NULL,
  `referee_id` BIGINT NOT NULL,
  `seed` BIGINT NOT NULL,
  `status` VARCHAR(10) NOT NULL DEFAULT 'SCHEDULED',
  `home_score` INT DEFAULT NULL,
  `away_score` INT DEFAULT NULL,
  `overtimes` INT DEFAULT NULL,
  `played_at` DATETIME DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_series_game` (`series_id`, `game_no`),
  KEY `fk_sg_home` (`home_team_id`),
  KEY `fk_sg_away` (`away_team_id`),
  KEY `fk_sg_referee` (`referee_id`),
  CONSTRAINT `fk_sg_series` FOREIGN KEY (`series_id`) REFERENCES `series` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_sg_home` FOREIGN KEY (`home_team_id`) REFERENCES `teams` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_sg_away` FOREIGN KEY (`away_team_id`) REFERENCES `teams` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_sg_referee` FOREIGN KEY (`referee_id`) REFERENCES `referees` (`id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------- rivalries (V8)
CREATE TABLE `rivalries` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(100) NOT NULL,
  `intensity` INT NOT NULL DEFAULT 5,
  `description` VARCHAR(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_rivalries_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `rivalry_teams` (
  `rivalry_id` BIGINT NOT NULL,
  `team_id` BIGINT NOT NULL,
  PRIMARY KEY (`rivalry_id`, `team_id`),
  KEY `idx_rivalry_teams_team` (`team_id`),
  CONSTRAINT `fk_rt_rivalry` FOREIGN KEY (`rivalry_id`) REFERENCES `rivalries` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_rt_team` FOREIGN KEY (`team_id`) REFERENCES `teams` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ================================================================ sample data (fictional; same as V2)
INSERT INTO `regions` (`name`, `short_name`, `description`) VALUES
  ('North Coast',   'NCO', 'Fictional coastal region'),
  ('Inland Plains', 'IPL', 'Fictional inland region');

INSERT INTO `teams` (`name`, `short_name`, `region_id`, `color_1`, `color_2`,
                     `inside_scoring`, `outside_shooting`, `playmaking`, `ball_security`,
                     `rebounding`, `perimeter_defense`, `interior_defense`, `discipline`) VALUES
  ('Harbor Hawks',   'HHK', (SELECT id FROM regions WHERE short_name = 'NCO'), '#0b3d91', '#ffd166', 62, 70, 66, 58, 55, 60, 52, 57),
  ('Summit Wolves',  'SWV', (SELECT id FROM regions WHERE short_name = 'NCO'), '#2f3e46', '#cad2c5', 68, 55, 60, 64, 72, 66, 70, 61),
  ('Granite Bears',  'GBR', (SELECT id FROM regions WHERE short_name = 'NCO'), '#5c3d2e', '#f4e3b1', 74, 48, 52, 59, 78, 50, 76, 66),
  ('Tide Rangers',   'TRG', (SELECT id FROM regions WHERE short_name = 'NCO'), '#00798c', '#edae49', 58, 72, 70, 54, 50, 64, 55, 52),
  ('Cedar Foxes',    'CFX', (SELECT id FROM regions WHERE short_name = 'NCO'), '#bc4b51', '#f4f1de', 60, 62, 64, 66, 57, 58, 59, 70),
  ('Iron Herons',    'IHR', (SELECT id FROM regions WHERE short_name = 'NCO'), '#3d405b', '#e07a5f', 52, 66, 56, 62, 54, 71, 60, 63),
  ('Prairie Bison',  'PBI', (SELECT id FROM regions WHERE short_name = 'IPL'), '#7f5539', '#ede0d4', 70, 50, 54, 56, 76, 52, 72, 58),
  ('Ember Lynx',     'ELX', (SELECT id FROM regions WHERE short_name = 'IPL'), '#d62828', '#fcbf49', 64, 68, 72, 60, 56, 55, 58, 54),
  ('Copper Stags',   'CST', (SELECT id FROM regions WHERE short_name = 'IPL'), '#b5651d', '#264653', 56, 60, 58, 70, 62, 68, 64, 72),
  ('Dune Vipers',    'DVP', (SELECT id FROM regions WHERE short_name = 'IPL'), '#e9c46a', '#264653', 66, 74, 68, 50, 52, 56, 50, 48),
  ('Willow Owls',    'WOW', (SELECT id FROM regions WHERE short_name = 'IPL'), '#386641', '#f2e8cf', 54, 58, 62, 68, 60, 62, 66, 74),
  ('Quartz Falcons', 'QFL', (SELECT id FROM regions WHERE short_name = 'IPL'), '#6d597a', '#eaac8b', 59, 64, 60, 57, 64, 59, 57, 60);

INSERT INTO `referees` (`name`, `strictness`, `advantage`, `consistency`, `technical_tendency`) VALUES
  ('R. Calder',    6, 5, 7, 5),
  ('M. Okoye',     3, 7, 5, 3),
  ('T. Lindqvist', 8, 3, 4, 7);

-- Shirt badges for the sample data (same as V9).
UPDATE `teams` SET `shirt_type` = 'STRIPES_VERTICAL'   WHERE `short_name` = 'HHK';
UPDATE `teams` SET `shirt_type` = 'HALF_VERTICAL'      WHERE `short_name` = 'SWV';
UPDATE `teams` SET `shirt_type` = 'SLEEVES'            WHERE `short_name` = 'GBR';
UPDATE `teams` SET `shirt_type` = 'GRADIENT'           WHERE `short_name` = 'TRG';
UPDATE `teams` SET `shirt_type` = 'DIAGONAL'           WHERE `short_name` = 'CFX';
UPDATE `teams` SET `shirt_type` = 'SASH'               WHERE `short_name` = 'IHR';
UPDATE `teams` SET `shirt_type` = 'STRIPES_HORIZONTAL' WHERE `short_name` = 'PBI';
UPDATE `teams` SET `shirt_type` = 'BURST_GRADIENT'     WHERE `short_name` = 'ELX';
UPDATE `teams` SET `shirt_type` = 'CHECKERED'          WHERE `short_name` = 'CST';
UPDATE `teams` SET `shirt_type` = 'LINE_VERTICAL'      WHERE `short_name` = 'DVP';
UPDATE `teams` SET `shirt_type` = 'WAVE'               WHERE `short_name` = 'WOW';
UPDATE `teams` SET `shirt_type` = 'SOLID'              WHERE `short_name` = 'QFL';
UPDATE `referees` SET `color_1` = '#1f2937', `color_2` = '#f9fafb', `color_3` = '#ffffff', `shirt_type` = 'SOLID';
