-- Season type REGION (double elimination: Winner bracket + Lower bracket, optional Play-In).
-- The seed (1 = best ELO when the season was created) is fixed per season and decides the bracket and home court.
ALTER TABLE season_teams ADD COLUMN seed INT NULL;
