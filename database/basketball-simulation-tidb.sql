-- Basketball Simulation - standalone schema + sample data for TiDB Cloud (MySQL-compatible).
-- Equivalent to Flyway migrations V1..V13 flattened into one script (a fresh database at the latest version).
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
  `elo` INT NOT NULL DEFAULT 1000,
  `deleted_at` TIMESTAMP NULL DEFAULT NULL,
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
  `deleted_at` TIMESTAMP NULL DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_referees_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------- seasons (V1 + meta V3 + cup_status V6)
CREATE TABLE `seasons` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `season_number` INT NOT NULL,
  `type` VARCHAR(10) NOT NULL DEFAULT 'LEAGUE',
  `name` VARCHAR(100) NOT NULL,
  `team_count` INT NOT NULL,
  `meta` VARCHAR(32) NOT NULL DEFAULT 'BALANCED',
  `status` VARCHAR(20) NOT NULL,
  `created_at` DATETIME NOT NULL,
  `cup_status` VARCHAR(12) NOT NULL DEFAULT 'NOT_STARTED',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_seasons_number` (`season_number`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- League/Cup: 4 conferences x 3 divisions. Region: conference/division are placeholders, `seed` is used (V13).
CREATE TABLE `season_teams` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `season_id` BIGINT NOT NULL,
  `team_id` BIGINT NOT NULL,
  `conference` VARCHAR(10) NOT NULL,
  `division` INT NOT NULL,
  `seed` INT NULL,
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
  `stage` VARCHAR(12) NOT NULL DEFAULT 'CONFERENCE',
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

-- ================================================================ sample data
INSERT INTO `referees` (`name`, `strictness`, `advantage`, `consistency`, `technical_tendency`) VALUES
  ('R. Calder',    6, 5, 7, 5),
  ('M. Okoye',     3, 7, 5, 3),
  ('T. Lindqvist', 8, 3, 4, 7);

-- Shirt/colours of the sample referees (same as V9).
UPDATE `referees` SET `color_1` = '#1f2937', `color_2` = '#f9fafb', `color_3` = '#ffffff', `shirt_type` = 'SOLID';

-- Teams of football-simulation (same as V10 + V11: no team short name; shirt type CARBON has no CSS -> SOLID).
INSERT INTO `regions` (`name`, `short_name`, `description`) VALUES
    ('Nhật Bản', 'JP', NULL),
    ('Ngoại Quốc', 'EN', NULL),
    ('Indonesia', 'ID', NULL),
    ('Dev_is', 'DV', NULL),
    ('mekPark', 'MP', 'trainee'),
    ('Announce', 'AN', 'staff');

INSERT INTO `teams` (`name`, `region_id`, `color_1`, `color_2`, `color_3`, `shirt_type`, `inside_scoring`, `outside_shooting`, `playmaking`, `ball_security`, `rebounding`, `perimeter_defense`, `interior_defense`, `discipline`) VALUES
    ('Suisei', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#009dff', '#005dd6', '#fcff5c', 'DIAMOND', 65, 67, 62, 67, 62, 67, 65, 52),
    ('Miko', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#ff85fb', '#ff47c5', '#e1ff00', 'FLOWER', 55, 59, 81, 69, 52, 57, 54, 52),
    ('Marine', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#dc0000', '#000000', '#ffff00', 'PLASMA_GRADIENT', 56, 57, 72, 81, 55, 57, 56, 55),
    ('Iroha', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#ffffff', '#fbff00', '#0da06f', 'DIAGONAL', 65, 69, 52, 57, 60, 57, 59, 54),
    ('Amelia', (SELECT id FROM `regions` WHERE `short_name` = 'EN'), '#ffff00', '#ffc800', '#00ccff', 'CROSS_FINE', 59, 60, 74, 71, 57, 57, 57, 57),
    ('Kronii', (SELECT id FROM `regions` WHERE `short_name` = 'EN'), '#0033ff', '#0300a3', '#ffffff', 'STRIPES_HORIZONTAL', 61, 62, 60, 62, 60, 62, 61, 60),
    ('Bijou', (SELECT id FROM `regions` WHERE `short_name` = 'EN'), '#ffffff', '#ffe5fd', '#7b00bd', 'FLAG_GRID', 54, 55, 66, 55, 52, 81, 66, 57),
    ('Kobo', (SELECT id FROM `regions` WHERE `short_name` = 'ID'), '#00d5ff', '#009dff', '#fff2f0', 'WAVE', 65, 74, 59, 55, 55, 54, 54, 55),
    ('Subaru', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#ffff00', '#ffffff', '#000000', 'SASH', 56, 55, 55, 55, 57, 69, 63, 59),
    ('Pekora', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#00fffb', '#ffffff', '#ffae00', 'STRIPES_VERTICAL', 64, 76, 71, 55, 52, 52, 52, 55),
    ('Fauna', (SELECT id FROM `regions` WHERE `short_name` = 'EN'), '#4aff47', '#ffd770', '#3860ff', 'FLAG_GRID', 56, 57, 64, 69, 55, 60, 58, 59),
    ('Ollie', (SELECT id FROM `regions` WHERE `short_name` = 'ID'), '#000000', '#b51c47', '#dbceed', 'FIREWORK', 63, 71, 59, 57, 55, 52, 54, 52),
    ('Ao', (SELECT id FROM `regions` WHERE `short_name` = 'DV'), '#004cff', '#000000', '#ffffff', 'HALF_HORIZONTAL', 51, 38, 57, 50, 64, 72, 68, 59),
    ('Fubuki', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#ffffff', '#000000', '#00fffb', 'LINE_VERTICAL', 57, 59, 55, 69, 55, 57, 56, 54),
    ('Azki', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#ff24af', '#491313', '#ffffff', 'DIAGONAL', 62, 55, 64, 60, 69, 69, 69, 62),
    ('Towa', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#ae00ff', '#000000', '#afff38', 'STRIPES_DIAGONAL', 55, 57, 57, 62, 54, 67, 60, 66),
    ('Cecilia', (SELECT id FROM `regions` WHERE `short_name` = 'EN'), '#1eff00', '#ffc800', '#ffffff', 'TRIANGLE_GRID', 69, 57, 64, 57, 81, 66, 73, 52),
    ('Gigi', (SELECT id FROM `regions` WHERE `short_name` = 'EN'), '#ffae00', '#ff6600', '#000000', 'FIREWORK', 66, 81, 76, 55, 50, 55, 53, 55),
    ('Calliope', (SELECT id FROM `regions` WHERE `short_name` = 'EN'), '#e673e8', '#4d0047', '#ffffff', 'BURST_GRADIENT', 60, 54, 69, 59, 67, 67, 67, 59),
    ('Kaela', (SELECT id FROM `regions` WHERE `short_name` = 'ID'), '#ffdd00', '#000000', '#ff0000', 'LINE_HORIZONTAL', 66, 55, 45, 52, 76, 72, 74, 66),
    ('Kanade', (SELECT id FROM `regions` WHERE `short_name` = 'DV'), '#fcff47', '#ffd500', '#96080f', 'STRIPES_DIAGONAL', 62, 62, 62, 69, 62, 55, 59, 57),
    ('Kanata', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#ffffff', '#80c8ff', '#01326f', 'CROSS_FINE', 57, 55, 54, 40, 59, 74, 66, 66),
    ('Raora', (SELECT id FROM `regions` WHERE `short_name` = 'EN'), '#ff6bd3', '#f9e5ff', '#94fff8', 'CONFETTI', 57, 55, 59, 71, 59, 59, 59, 66),
    ('Nerissa', (SELECT id FROM `regions` WHERE `short_name` = 'EN'), '#003cff', '#030303', '#ffffff', 'GRADIENT', 66, 55, 54, 69, 76, 62, 69, 57),
    ('Baelz', (SELECT id FROM `regions` WHERE `short_name` = 'EN'), '#ff0000', '#00ffbf', '#ffdd00', 'BURST_GRADIENT', 60, 67, 45, 55, 54, 55, 54, 52),
    ('Zeta', (SELECT id FROM `regions` WHERE `short_name` = 'ID'), '#ffffff', '#d7efeb', '#000000', 'PLASMA_GRADIENT', 57, 57, 59, 72, 57, 59, 58, 59),
    ('Hajime', (SELECT id FROM `regions` WHERE `short_name` = 'DV'), '#dca9f4', '#ffffff', '#ffffff', 'GRADIENT', 54, 57, 42, 69, 52, 52, 52, 55),
    ('Chihaya', (SELECT id FROM `regions` WHERE `short_name` = 'DV'), '#119764', '#000000', '#ffffff', 'CHECKERED', 60, 59, 54, 57, 62, 69, 66, 71),
    ('Korone', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#ffaa00', '#d62424', '#ffffff', 'CONFETTI', 68, 74, 59, 43, 62, 54, 58, 55),
    ('Elizabeth', (SELECT id FROM `regions` WHERE `short_name` = 'EN'), '#ff0000', '#000000', '#4baffb', 'HALF_HORIZONTAL', 66, 57, 52, 57, 74, 74, 74, 59),
    ('Moona', (SELECT id FROM `regions` WHERE `short_name` = 'ID'), '#9427dd', '#000000', '#fff261', 'GRADIENT', 57, 57, 57, 62, 57, 57, 57, 57),
    ('Raden', (SELECT id FROM `regions` WHERE `short_name` = 'DV'), '#068449', '#000000', '#ffef8a', 'STRIPES_VERTICAL', 51, 54, 76, 76, 49, 55, 52, 50),
    ('Fuwamoco', (SELECT id FROM `regions` WHERE `short_name` = 'EN'), '#05e2ff', '#f67aff', '#ffffff', 'HALF_VERTICAL', 55, 57, 54, 69, 54, 57, 55, 54),
    ('Matsuri', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#ffae00', '#bd2828', '#ffffff', 'FIREWORK', 60, 71, 52, 60, 49, 35, 40, 59),
    ('Okayu', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#e27aff', '#000000', '#ffffff', 'SLEEVES', 58, 59, 62, 57, 57, 62, 60, 64),
    ('Vivi', (SELECT id FROM `regions` WHERE `short_name` = 'DV'), '#ff66cf', '#ffffff', '#5cceff', 'SLEEVES', 58, 55, 54, 55, 60, 72, 66, 81),
    ('Riona', (SELECT id FROM `regions` WHERE `short_name` = 'DV'), '#fd4e69', '#000000', '#f5f5f5', 'STRIPES_DIAGONAL', 63, 67, 59, 59, 59, 57, 58, 54),
    ('Gura', (SELECT id FROM `regions` WHERE `short_name` = 'EN'), '#00b4ff', '#00dcff', '#ffffff', 'DOTS', 57, 66, 69, 55, 49, 57, 53, 57),
    ('Aqua', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#ffb3fc', '#ffdbfd', '#006eff', 'WAVE', 54, 66, 59, 55, 43, 55, 49, 59),
    ('Risu', (SELECT id FROM `regions` WHERE `short_name` = 'ID'), '#ffc7e2', '#ffffff', '#880c0c', 'DIAMOND', 54, 55, 55, 69, 54, 55, 54, 64),
    ('Chloe', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#ff0000', '#000000', '#ffffff', 'STRIPES_DIAGONAL', 62, 72, 60, 43, 52, 52, 52, 49),
    ('Koyori', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#ffccfd', '#ffffff', '#4dffdb', 'TRIANGLE_GRID', 53, 55, 67, 60, 50, 66, 58, 50),
    ('Kiara', (SELECT id FROM `regions` WHERE `short_name` = 'EN'), '#ff9500', '#4dff00', '#ffffff', 'DIAGONAL', 62, 66, 54, 57, 59, 57, 58, 57),
    ('Watame', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#ffee33', '#ffffff', '#8a3700', 'CONCENTRIC', 44, 35, 49, 62, 57, 76, 66, 66),
    ('Shiori', (SELECT id FROM `regions` WHERE `short_name` = 'EN'), '#ffffff', '#000000', '#e9adff', 'DIAGONAL', 66, 69, 76, 60, 64, 59, 61, 49),
    ('Ayame', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#ff3d3d', '#ffffff', '#000000', 'SASH', 57, 62, 57, 45, 52, 55, 54, 64),
    ('Irys', (SELECT id FROM `regions` WHERE `short_name` = 'EN'), '#ff00bb', '#b300ad', '#ffffff', 'BURST_GRADIENT', 57, 69, 59, 59, 45, 52, 49, 55),
    ('Niko', (SELECT id FROM `regions` WHERE `short_name` = 'DV'), '#ff7300', '#000000', '#ffffff', 'STRIPES_VERTICAL', 62, 59, 57, 54, 66, 69, 67, 57),
    ('Nene', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#ffdd00', '#ff9500', '#ffffff', 'DOTS', 54, 55, 50, 67, 54, 55, 54, 59),
    ('Anya', (SELECT id FROM `regions` WHERE `short_name` = 'ID'), '#ffc800', '#8a3700', '#0007db', 'SOLID', 49, 49, 57, 72, 49, 49, 49, 57),
    ('Lui', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#c7006a', '#000000', '#ffffff', 'SOLID', 62, 54, 54, 62, 71, 69, 70, 66),
    ('Noel', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#ffffff', '#e6e6e6', '#000f80', 'SOLID', 68, 60, 42, 54, 76, 76, 76, 57),
    ('Lamy', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#00fbff', '#ffffff', '#ffffff', 'GRADIENT', 56, 59, 54, 67, 54, 60, 57, 57),
    ('Sora', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#006eff', '#ffffff', '#ffffff', 'SOLID', 58, 55, 42, 55, 60, 67, 64, 59),
    ('Mio', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#ff0000', '#000000', '#ffffff', 'DIAMOND', 50, 49, 49, 67, 52, 57, 54, 74),
    ('Ina''nis', (SELECT id FROM `regions` WHERE `short_name` = 'EN'), '#7300ff', '#ff9d5c', '#ffffff', 'CONFETTI', 54, 57, 60, 62, 52, 57, 54, 54),
    ('Aki', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#ff0088', '#009dff', '#fdff80', 'BURST_GRADIENT', 54, 45, 49, 45, 62, 72, 67, 71),
    ('Su', (SELECT id FROM `regions` WHERE `short_name` = 'DV'), '#00ffd5', '#ec8fff', '#ffff00', 'TRIANGLE_GRID', 53, 62, 57, 55, 43, 55, 49, 57),
    ('Reine', (SELECT id FROM `regions` WHERE `short_name` = 'ID'), '#002aff', '#1ac793', '#ffffff', 'DIAMOND', 55, 49, 55, 49, 62, 69, 66, 57),
    ('Mumei', (SELECT id FROM `regions` WHERE `short_name` = 'EN'), '#d69200', '#02925b', '#ffffff', 'STRIPES_DIAGONAL', 68, 76, 52, 60, 60, 45, 53, 38),
    ('Flare', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#ff9600', '#ff5900', '#a8e2ff', 'FLAG_GRID', 60, 62, 64, 57, 59, 55, 57, 59),
    ('Botan', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#000000', '#ffffff', '#c4ffc2', 'SOLID', 68, 71, 45, 55, 66, 45, 55, 57),
    ('Polka', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#ff0000', '#0091ff', '#ffdd00', 'STRIPES_DIAGONAL', 63, 72, 52, 54, 54, 50, 52, 57),
    ('Laplus', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#5900ff', '#000000', '#ffffff', 'STRIPES_HORIZONTAL', 47, 45, 64, 74, 49, 45, 47, 60),
    ('Neon', (SELECT id FROM `regions` WHERE `short_name` = 'MP'), '#fbecb6', '#57fffc', '#8d6db6', 'PLASMA_GRADIENT', 53, 54, 60, 57, 52, 54, 53, 49),
    ('Mira', (SELECT id FROM `regions` WHERE `short_name` = 'MP'), '#000000', '#ffd500', '#ffff00', 'CROSS_FINE', 52, 62, 60, 54, 42, 50, 46, 52),
    ('Lyra', (SELECT id FROM `regions` WHERE `short_name` = 'MP'), '#ffffff', '#d1b3ff', '#5900ff', 'BURST_GRADIENT', 54, 49, 54, 49, 59, 59, 59, 59),
    ('Rirara', (SELECT id FROM `regions` WHERE `short_name` = 'MP'), '#00b3ff', '#f7b8ff', '#ffffff', 'CONCENTRIC', 54, 62, 49, 54, 47, 49, 48, 49),
    ('Hinami', (SELECT id FROM `regions` WHERE `short_name` = 'MP'), '#f3ff4d', '#ff8ae0', '#fde5ff', 'STRIPES_DIAGONAL', 48, 50, 54, 60, 45, 50, 48, 52),
    ('Sayana', (SELECT id FROM `regions` WHERE `short_name` = 'MP'), '#000000', '#5900ff', '#bdddff', 'CHECKERED', 56, 55, 43, 35, 57, 69, 63, 55),
    ('Shion', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#a600ff', '#008f0a', '#ffffff', 'STRIPES_HORIZONTAL', 54, 62, 57, 54, 45, 54, 49, 59),
    ('Iofifteen', (SELECT id FROM `regions` WHERE `short_name` = 'ID'), '#25db00', '#ff66f2', '#fff5c2', 'CONFETTI', 56, 59, 50, 55, 54, 55, 54, 52),
    ('Mel', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#ffea00', '#ffa200', '#ff0000', 'LINE_HORIZONTAL', 53, 60, 49, 54, 45, 50, 48, 54),
    ('Rushia', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#00ff00', '#3c3cff', '#ff8080', 'SLEEVES', 65, 74, 45, 57, 55, 35, 43, 45),
    ('Haachama', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#ff0000', '#ffa000', '#ffff78', 'FIREWORK', 59, 55, 55, 59, 62, 52, 57, 45),
    ('Coco', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#ffaa00', '#ff5000', '#9650ff', 'PLASMA_GRADIENT', 56, 54, 59, 57, 59, 54, 56, 57),
    ('Luna', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#fab3ff', '#99d8ff', '#ffffff', 'GRADIENT', 49, 57, 57, 59, 40, 55, 48, 57),
    ('Roboco', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#c30065', '#550057', '#ff9494', 'TRIANGLE_GRID', 42, 35, 45, 66, 54, 59, 56, 55),
    ('Ririka', (SELECT id FROM `regions` WHERE `short_name` = 'DV'), '#ff9678', '#ffb4d2', '#d2e1ff', 'DIAMOND', 56, 57, 52, 55, 55, 66, 60, 54),
    ('Choco', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#ff85f5', '#ffffff', '#fff700', 'CROSS_FINE', 52, 55, 45, 57, 49, 64, 56, 54),
    ('Sana', (SELECT id FROM `regions` WHERE `short_name` = 'EN'), '#be6b27', '#ff85b6', '#fdebff', 'CONFETTI', 59, 54, 45, 55, 64, 74, 69, 52),
    ('A-chan', (SELECT id FROM `regions` WHERE `short_name` = 'AN'), '#001475', '#000000', '#5cc0ff', 'FLAG_GRID', 49, 45, 57, 54, 52, 66, 59, 52),
    ('Nodoka', (SELECT id FROM `regions` WHERE `short_name` = 'AN'), '#95ff80', '#fff0fd', '#804400', 'STRIPES_VERTICAL', 51, 54, 45, 57, 49, 45, 47, 54),
    ('Michiru', (SELECT id FROM `regions` WHERE `short_name` = 'AN'), '#ff0088', '#ffffff', '#ffdd00', 'SOLID', 52, 55, 57, 59, 49, 52, 50, 49),
    ('Sayaka', (SELECT id FROM `regions` WHERE `short_name` = 'AN'), '#ffe27a', '#ffffff', '#98f0c3', 'SASH', 57, 59, 49, 54, 55, 45, 50, 52),
    ('Yuki', (SELECT id FROM `regions` WHERE `short_name` = 'AN'), '#6bf5ff', '#ffffff', '#525dff', 'FLOWER', 55, 54, 52, 52, 57, 62, 60, 52),
    ('Fuwawa', (SELECT id FROM `regions` WHERE `short_name` = 'EN'), '#33ccff', '#ffffff', '#ff8ac8', 'CROSS_FINE', 55, 52, 50, 57, 59, 64, 61, 54),
    ('Mococo', (SELECT id FROM `regions` WHERE `short_name` = 'EN'), '#ff80e3', '#ffffff', '#8fe9ff', 'TRIANGLE_GRID', 56, 60, 54, 55, 52, 50, 51, 50),
    ('Kyoko', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#ff8800', '#006eff', '#d9ffd6', 'SLEEVES', 55, 54, 45, 59, 57, 55, 56, 52),
    ('Tsuzuri', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#eb0000', '#ffff00', '#ffffc8', 'LINE_VERTICAL', 56, 55, 54, 60, 57, 54, 55, 50),
    ('Mela', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#4249ff', '#6bbfff', '#ff80e3', 'HALF_VERTICAL', 52, 59, 57, 55, 45, 50, 48, 55),
    ('Sopia', (SELECT id FROM `regions` WHERE `short_name` = 'JP'), '#6338ff', '#61caff', '#ffdc5c', 'BURST_GRADIENT', 53, 54, 66, 55, 52, 59, 55, 45);
