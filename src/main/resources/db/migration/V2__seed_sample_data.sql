-- Fictional sample data (no real franchises).
INSERT INTO regions (name, short_name, description) VALUES
    ('North Coast',   'NCO', 'Fictional coastal region'),
    ('Inland Plains', 'IPL', 'Fictional inland region');

INSERT INTO teams (name, short_name, region_id, color_1, color_2,
                   inside_scoring, outside_shooting, playmaking, ball_security,
                   rebounding, perimeter_defense, interior_defense, discipline) VALUES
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

INSERT INTO referees (name, strictness, advantage, consistency, technical_tendency) VALUES
    ('R. Calder',    6, 5, 7, 5),
    ('M. Okoye',     3, 7, 5, 3),
    ('T. Lindqvist', 8, 3, 4, 7);
