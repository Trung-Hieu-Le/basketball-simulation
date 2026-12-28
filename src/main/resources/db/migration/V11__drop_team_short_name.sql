-- Team badges now show the team name (like football-simulation), so the short name is not needed.
ALTER TABLE teams DROP COLUMN short_name;
