CREATE TABLE cricket_team (
  team_id CHAR(36) NOT NULL,
  owner_id VARCHAR(36) NOT NULL,
  name VARCHAR(100) NOT NULL,
  short_name VARCHAR(20),
  description VARCHAR(500),
  logo_url VARCHAR(500),
  home_ground VARCHAR(200),
  is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  PRIMARY KEY (team_id),
  UNIQUE KEY uk_team_owner_name (owner_id, name)
);

CREATE TABLE cricket_player (
  player_id CHAR(36) NOT NULL,
  owner_id VARCHAR(36) NOT NULL,
  full_name VARCHAR(100) NOT NULL,
  display_name VARCHAR(100),
  profile_image_url VARCHAR(500),
  batting_style VARCHAR(30),
  bowling_style VARCHAR(50),
  primary_role VARCHAR(30),
  jersey_number VARCHAR(10),
  date_of_birth DATE,
  notes VARCHAR(1000),
  is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  PRIMARY KEY (player_id),
  UNIQUE KEY uk_player_owner_name (owner_id, full_name)
);

CREATE TABLE cricket_team_player (
  team_player_id CHAR(36) NOT NULL,
  team_id CHAR(36) NOT NULL,
  player_id CHAR(36) NOT NULL,
  role_in_team VARCHAR(30),
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  PRIMARY KEY (team_player_id),
  UNIQUE KEY uk_team_player (team_id, player_id),
  CONSTRAINT fk_tp_team FOREIGN KEY (team_id) REFERENCES cricket_team(team_id),
  CONSTRAINT fk_tp_player FOREIGN KEY (player_id) REFERENCES cricket_player(player_id)
);

CREATE TABLE cricket_tournament (
  tournament_id CHAR(36) NOT NULL,
  owner_id VARCHAR(36) NOT NULL,
  name VARCHAR(100) NOT NULL,
  description VARCHAR(1000),
  logo_url VARCHAR(500),
  start_date DATE,
  end_date DATE,
  venue VARCHAR(200),
  format VARCHAR(30),
  status VARCHAR(20) NOT NULL,
  is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  PRIMARY KEY (tournament_id),
  UNIQUE KEY uk_tournament_owner_name (owner_id, name)
);

CREATE TABLE cricket_tournament_team (
  tournament_team_id CHAR(36) NOT NULL,
  tournament_id CHAR(36) NOT NULL,
  team_id CHAR(36) NOT NULL,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  PRIMARY KEY (tournament_team_id),
  UNIQUE KEY uk_tournament_team (tournament_id, team_id),
  CONSTRAINT fk_tt_tournament FOREIGN KEY (tournament_id) REFERENCES cricket_tournament(tournament_id),
  CONSTRAINT fk_tt_team FOREIGN KEY (team_id) REFERENCES cricket_team(team_id)
);

CREATE TABLE cricket_match (
  match_id CHAR(36) NOT NULL,
  owner_id VARCHAR(36),
  team_a_id CHAR(36) NOT NULL,
  team_b_id CHAR(36) NOT NULL,
  tournament_id CHAR(36),
  match_format VARCHAR(20) NOT NULL,
  overs_per_innings INT,
  players_per_team INT,
  max_overs_per_bowler INT,
  balls_per_over INT NOT NULL,
  innings_count INT NOT NULL,
  allow_tie BOOLEAN NOT NULL,
  super_over_enabled BOOLEAN NOT NULL,
  ball_type VARCHAR(20),
  venue VARCHAR(200),
  match_date DATE,
  toss_winner_id CHAR(36),
  toss_decision VARCHAR(10),
  status VARCHAR(20) NOT NULL,
  current_innings INT NOT NULL,
  current_target INT,
  match_result VARCHAR(500),
  version BIGINT NOT NULL,
  is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  PRIMARY KEY (match_id),
  INDEX idx_match_owner (owner_id),
  INDEX idx_match_status (status)
);

CREATE TABLE cricket_innings (
  innings_id CHAR(36) NOT NULL,
  match_id CHAR(36) NOT NULL,
  batting_team_id CHAR(36) NOT NULL,
  bowling_team_id CHAR(36) NOT NULL,
  innings_number INT NOT NULL,
  status VARCHAR(20) NOT NULL,
  total_runs INT NOT NULL,
  wickets_lost INT NOT NULL,
  legal_balls INT NOT NULL,
  target INT,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  PRIMARY KEY (innings_id),
  UNIQUE KEY uk_match_innings (match_id, innings_number),
  CONSTRAINT fk_innings_match FOREIGN KEY (match_id) REFERENCES cricket_match(match_id)
);

CREATE TABLE cricket_delivery (
  delivery_id CHAR(36) NOT NULL,
  event_id CHAR(36) NOT NULL,
  match_id CHAR(36) NOT NULL,
  innings_id CHAR(36) NOT NULL,
  sequence_number INT NOT NULL,
  over_number INT NOT NULL,
  striker_id CHAR(36) NOT NULL,
  non_striker_id CHAR(36) NOT NULL,
  bowler_id CHAR(36) NOT NULL,
  batter_runs INT NOT NULL,
  extra_type VARCHAR(20) NOT NULL,
  extra_runs INT NOT NULL,
  penalty_runs INT NOT NULL,
  is_wicket BOOLEAN NOT NULL,
  dismissal_type VARCHAR(30),
  dismissed_player_id CHAR(36),
  fielder_id CHAR(36),
  commentary VARCHAR(500),
  event_version INT NOT NULL,
  timestamp DATETIME(6) NOT NULL,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  PRIMARY KEY (delivery_id),
  UNIQUE KEY uk_delivery_event (event_id),
  UNIQUE KEY uk_delivery_sequence (innings_id, sequence_number),
  INDEX idx_delivery_match (match_id),
  CONSTRAINT fk_delivery_innings FOREIGN KEY (innings_id) REFERENCES cricket_innings(innings_id)
);

CREATE TABLE cricket_match_access (
  match_access_id CHAR(36) NOT NULL,
  match_id CHAR(36) NOT NULL,
  scorer_credential_hash CHAR(64),
  public_viewing_token_hash CHAR(64),
  scorer_owner_id VARCHAR(36),
  access_status VARCHAR(20) NOT NULL,
  expires_at DATETIME(6),
  revoked_at DATETIME(6),
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  PRIMARY KEY (match_access_id),
  UNIQUE KEY uk_match_access_match (match_id),
  UNIQUE KEY uk_match_public_token (public_viewing_token_hash),
  CONSTRAINT fk_access_match FOREIGN KEY (match_id) REFERENCES cricket_match(match_id)
);
