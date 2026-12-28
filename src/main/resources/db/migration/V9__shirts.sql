-- Shirt badge, like football-simulation: three colours and a shirt pattern (enum ShirtType, stored by name).
-- Teams already had color_1 / color_2; referees get all three plus a pattern. One column per ALTER (TiDB friendly).
ALTER TABLE teams ADD COLUMN color_3 VARCHAR(7) NOT NULL DEFAULT '#ffffff';
ALTER TABLE teams ADD COLUMN shirt_type VARCHAR(30) NOT NULL DEFAULT 'GRADIENT';

ALTER TABLE referees ADD COLUMN color_1 VARCHAR(7) NOT NULL DEFAULT '#000000';
ALTER TABLE referees ADD COLUMN color_2 VARCHAR(7) NOT NULL DEFAULT '#ffffff';
ALTER TABLE referees ADD COLUMN color_3 VARCHAR(7) NOT NULL DEFAULT '#ffffff';
ALTER TABLE referees ADD COLUMN shirt_type VARCHAR(30) NOT NULL DEFAULT 'SOLID';

-- Give the fictional sample teams a variety of shirts (other teams keep the default).
UPDATE teams SET shirt_type = 'STRIPES_VERTICAL'   WHERE short_name = 'HHK';
UPDATE teams SET shirt_type = 'HALF_VERTICAL'      WHERE short_name = 'SWV';
UPDATE teams SET shirt_type = 'SLEEVES'            WHERE short_name = 'GBR';
UPDATE teams SET shirt_type = 'GRADIENT'           WHERE short_name = 'TRG';
UPDATE teams SET shirt_type = 'DIAGONAL'           WHERE short_name = 'CFX';
UPDATE teams SET shirt_type = 'SASH'               WHERE short_name = 'IHR';
UPDATE teams SET shirt_type = 'STRIPES_HORIZONTAL' WHERE short_name = 'PBI';
UPDATE teams SET shirt_type = 'BURST_GRADIENT'     WHERE short_name = 'ELX';
UPDATE teams SET shirt_type = 'CHECKERED'          WHERE short_name = 'CST';
UPDATE teams SET shirt_type = 'LINE_VERTICAL'      WHERE short_name = 'DVP';
UPDATE teams SET shirt_type = 'WAVE'               WHERE short_name = 'WOW';
UPDATE teams SET shirt_type = 'SOLID'              WHERE short_name = 'QFL';

-- Sample referees: dark shirt with a light trim.
UPDATE referees SET color_1 = '#1f2937', color_2 = '#f9fafb', color_3 = '#ffffff', shirt_type = 'SOLID';
