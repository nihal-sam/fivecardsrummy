-- Relational SQL Schema for Five Cards Backend (SQLite / MySQL / PostgreSQL compatible)

CREATE TABLE IF NOT EXISTS devices (
    device_id VARCHAR(128) PRIMARY KEY,
    platform VARCHAR(32) NOT NULL DEFAULT 'android',
    app_version VARCHAR(32) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_seen_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS five_card_matches (
    id VARCHAR(64) PRIMARY KEY,
    device_id VARCHAR(128) NOT NULL,
    game_name VARCHAR(32) NOT NULL DEFAULT '5 CARDS',
    target_score INTEGER NOT NULL CHECK (target_score >= 1 AND target_score <= 100000),
    wrong_show_points INTEGER NOT NULL DEFAULT 50 CHECK (wrong_show_points >= 0 AND wrong_show_points <= 1000),
    date_millis BIGINT NOT NULL,
    is_finished BOOLEAN NOT NULL DEFAULT FALSE,
    winner_name VARCHAR(60) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_matches_device
        FOREIGN KEY (device_id) REFERENCES devices(device_id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_five_card_matches_device_date
    ON five_card_matches (device_id, date_millis DESC);

CREATE TABLE IF NOT EXISTS match_players (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    match_id VARCHAR(64) NOT NULL,
    player_order INTEGER NOT NULL,
    name VARCHAR(50) NOT NULL,
    CONSTRAINT fk_players_match
        FOREIGN KEY (match_id) REFERENCES five_card_matches(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_match_players_match_order
    ON match_players (match_id, player_order);

CREATE TABLE IF NOT EXISTS match_round_scores (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    player_id INTEGER NOT NULL,
    round_index INTEGER NOT NULL CHECK (round_index >= 0 AND round_index < 100),
    score_value VARCHAR(16) NOT NULL DEFAULT '',
    CONSTRAINT fk_scores_player
        FOREIGN KEY (player_id) REFERENCES match_players(id) ON DELETE CASCADE,
    CONSTRAINT uq_player_round UNIQUE (player_id, round_index)
);
