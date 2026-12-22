-- ============================================================================
-- 1. GAMES TABLE
-- Stores metadata and rules for each Rummy session.
-- ============================================================================
CREATE TABLE games (
    id INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name VARCHAR(30) NOT NULL,
    -- Optional elimination threshold (e.g., 101 or 201 for Pool Rummy; NULL for Points Rummy)
    max_points INT NULL CHECK (max_points > 0),
    status VARCHAR(20) NOT NULL DEFAULT 'STARTED'
        CHECK (status IN ('STARTED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED')),
    -- Foreign key added after game_players is created to avoid circular dependency
    winner_id INT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMPTZ NULL,

    -- Ensures completed_at is only set when the game is actually finished
    CONSTRAINT chk_completed_at CHECK (
        (status = 'COMPLETED' AND completed_at IS NOT NULL) OR
        (status <> 'COMPLETED')
    )
);

-- ============================================================================
-- 2. GAME PLAYERS TABLE (Renamed from 'users' for clarity)
-- Represents players participating in a specific game session.
-- ============================================================================
CREATE TABLE game_players (
    id INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    game_id INT NOT NULL,
    name VARCHAR(30) NOT NULL,
    is_out BOOLEAN NOT NULL DEFAULT FALSE,
    -- Tracks how many times a player rejoined after being eliminated (Pool Rummy)
    rejoin_count INT NOT NULL DEFAULT 0 CHECK (rejoin_count >= 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    -- Prevents duplicate player names within the same game
    CONSTRAINT uq_game_player_name UNIQUE (game_id, name),

    -- Composite unique key used by 'scores' to guarantee player belongs to the game
    CONSTRAINT uq_player_id_game_id UNIQUE (id, game_id),

    CONSTRAINT fk_players_game
        FOREIGN KEY (game_id)
        REFERENCES games(id)
        ON DELETE CASCADE
);

-- Link games.winner_id back to the winning player
ALTER TABLE games
ADD CONSTRAINT fk_games_winner
FOREIGN KEY (winner_id)
REFERENCES game_players(id)
ON DELETE SET NULL;

-- ============================================================================
-- 3. SCORES TABLE
-- Tracks round-by-round points and round outcomes for each player.
-- ============================================================================
CREATE TABLE scores (
    id INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    game_id INT NOT NULL,
    player_id INT NOT NULL,
    round INT NOT NULL CHECK (round > 0),
    score INT NOT NULL DEFAULT 0 CHECK (score >= 0),
    -- Captures how the round ended for this player (helpful for Pool/Points Rummy rules)
    round_status VARCHAR(20) NOT NULL DEFAULT 'PLAYED'
        CHECK (round_status IN ('WINNER', 'PLAYED', 'FIRST_DROP', 'MIDDLE_DROP', 'FULL_COUNT')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    -- Ensures a player only has one score entry per round in a game
    CONSTRAINT uq_game_player_round UNIQUE (game_id, player_id, round),

    -- Composite FK prevents inserting a score with mismatched game_id and player_id
    CONSTRAINT fk_scores_player_in_game
        FOREIGN KEY (player_id, game_id)
        REFERENCES game_players(id, game_id)
        ON DELETE CASCADE
);