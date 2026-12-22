-- A quick match is scored with team names only: its players are stand-ins made up from the match id
-- and never stored, so it has no cricket_match_player rows. Existing matches stay full matches.
ALTER TABLE cricket_match
  ADD COLUMN is_quick BOOLEAN NOT NULL DEFAULT FALSE;
