-- Users table already exists on the original server but was never part of V1.
CREATE TABLE IF NOT EXISTS users (
  user_id VARCHAR(100) NOT NULL,
  status VARCHAR(10) NOT NULL,
  last_seen_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  email VARCHAR(100) NOT NULL,
  PRIMARY KEY (user_id)
);

-- Playing XI for one match. The name is kept so old scorecards survive renames.
CREATE TABLE cricket_match_player (
  match_player_id CHAR(36) NOT NULL,
  match_id CHAR(36) NOT NULL,
  team_id CHAR(36) NOT NULL,
  player_id CHAR(36) NOT NULL,
  player_name VARCHAR(100) NOT NULL,
  batting_order INT NOT NULL,
  is_captain BOOLEAN NOT NULL DEFAULT FALSE,
  is_keeper BOOLEAN NOT NULL DEFAULT FALSE,
  is_substitute BOOLEAN NOT NULL DEFAULT FALSE,
  PRIMARY KEY (match_player_id),
  UNIQUE KEY uk_match_player (match_id, player_id),
  INDEX idx_match_player_player (player_id),
  CONSTRAINT fk_mp_match FOREIGN KEY (match_id) REFERENCES cricket_match(match_id),
  CONSTRAINT fk_mp_team FOREIGN KEY (team_id) REFERENCES cricket_team(team_id),
  CONSTRAINT fk_mp_player FOREIGN KEY (player_id) REFERENCES cricket_player(player_id)
);

ALTER TABLE cricket_match
  ADD COLUMN title VARCHAR(150),
  ADD COLUMN stage VARCHAR(30),
  ADD COLUMN match_number INT,
  ADD COLUMN winner_team_id CHAR(36),
  ADD COLUMN result_type VARCHAR(20),
  ADD COLUMN free_hit_enabled BOOLEAN NOT NULL DEFAULT TRUE,
  ADD COLUMN wide_runs INT NOT NULL DEFAULT 1,
  ADD COLUMN no_ball_runs INT NOT NULL DEFAULT 1,
  ADD COLUMN client_ref VARCHAR(64),
  ADD UNIQUE KEY uk_match_client_ref (owner_id, client_ref),
  ADD INDEX idx_match_tournament (tournament_id);

ALTER TABLE cricket_innings
  ADD COLUMN is_super_over BOOLEAN NOT NULL DEFAULT FALSE,
  ADD COLUMN current_striker_id CHAR(36),
  ADD COLUMN current_non_striker_id CHAR(36),
  ADD COLUMN current_bowler_id CHAR(36);

ALTER TABLE cricket_delivery
  ADD COLUMN is_boundary BOOLEAN NOT NULL DEFAULT FALSE,
  ADD COLUMN is_free_hit BOOLEAN NOT NULL DEFAULT FALSE,
  ADD COLUMN counts_as_ball BOOLEAN NOT NULL DEFAULT TRUE,
  ADD COLUMN secondary_extra_type VARCHAR(20);

ALTER TABLE cricket_tournament
  ADD COLUMN points_win INT NOT NULL DEFAULT 2,
  ADD COLUMN points_tie INT NOT NULL DEFAULT 1,
  ADD COLUMN points_no_result INT NOT NULL DEFAULT 1,
  ADD COLUMN points_loss INT NOT NULL DEFAULT 0,
  ADD COLUMN client_ref VARCHAR(64),
  ADD COLUMN active_name VARCHAR(100) GENERATED ALWAYS AS (IF(is_deleted, NULL, name)) STORED,
  DROP INDEX uk_tournament_owner_name,
  ADD UNIQUE KEY uk_tournament_owner_active_name (owner_id, active_name),
  ADD UNIQUE KEY uk_tournament_client_ref (owner_id, client_ref);

ALTER TABLE cricket_team
  ADD COLUMN client_ref VARCHAR(64),
  ADD COLUMN active_name VARCHAR(100) GENERATED ALWAYS AS (IF(is_deleted, NULL, name)) STORED,
  DROP INDEX uk_team_owner_name,
  ADD UNIQUE KEY uk_team_owner_active_name (owner_id, active_name),
  ADD UNIQUE KEY uk_team_client_ref (owner_id, client_ref);

ALTER TABLE cricket_player
  ADD COLUMN client_ref VARCHAR(64),
  ADD COLUMN active_name VARCHAR(100) GENERATED ALWAYS AS (IF(is_deleted, NULL, full_name)) STORED,
  DROP INDEX uk_player_owner_name,
  ADD UNIQUE KEY uk_player_owner_active_name (owner_id, active_name),
  ADD UNIQUE KEY uk_player_client_ref (owner_id, client_ref);

ALTER TABLE cricket_match_access
  ADD COLUMN link_version INT NOT NULL DEFAULT 1;
