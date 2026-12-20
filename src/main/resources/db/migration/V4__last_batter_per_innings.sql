-- Whether the last batter plays on can be changed at the end of an innings, without touching
-- innings already finished. The match keeps the choice for the innings still to come.
ALTER TABLE cricket_innings
  ADD COLUMN last_man_stands BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE cricket_innings i
  JOIN cricket_match m ON m.match_id = i.match_id
  SET i.last_man_stands = m.last_man_stands;
