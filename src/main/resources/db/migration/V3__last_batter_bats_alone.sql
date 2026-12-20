-- Optional playing condition: the last batter carries on alone, so a ball may have no non-striker.
ALTER TABLE cricket_match
  ADD COLUMN last_man_stands BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE cricket_delivery
  MODIFY COLUMN non_striker_id CHAR(36) NULL;
