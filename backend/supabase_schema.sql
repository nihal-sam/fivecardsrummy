-- ============================================================================
-- Five Cards & Rummy — Supabase PostgreSQL Schema & RPC API
-- Paste this entire script into Supabase -> SQL Editor -> Run.
-- Both 5 Cards and Rummy use this cloud schema with isolated tables & Most Wins.
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- 1. Tables ------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS public.devices (
    device_id         TEXT PRIMARY KEY,
    platform          TEXT NOT NULL DEFAULT 'android',
    app_version       TEXT,
    brand             TEXT,
    manufacturer      TEXT,
    model             TEXT,
    phone_name        TEXT,
    device_type       TEXT,
    os_version        TEXT,
    sdk_int           INTEGER,
    app_build_number  INTEGER,
    created_at_millis BIGINT NOT NULL,
    last_seen_millis  BIGINT NOT NULL
);

ALTER TABLE public.devices ADD COLUMN IF NOT EXISTS brand TEXT;
ALTER TABLE public.devices ADD COLUMN IF NOT EXISTS manufacturer TEXT;
ALTER TABLE public.devices ADD COLUMN IF NOT EXISTS model TEXT;
ALTER TABLE public.devices ADD COLUMN IF NOT EXISTS phone_name TEXT;
ALTER TABLE public.devices ADD COLUMN IF NOT EXISTS device_type TEXT;
ALTER TABLE public.devices ADD COLUMN IF NOT EXISTS os_version TEXT;
ALTER TABLE public.devices ADD COLUMN IF NOT EXISTS sdk_int INTEGER;
ALTER TABLE public.devices ADD COLUMN IF NOT EXISTS app_build_number INTEGER;

CREATE INDEX IF NOT EXISTS idx_devices_model_phone_name
    ON public.devices (lower(trim(model)), lower(trim(phone_name)));

CREATE TABLE IF NOT EXISTS public.five_card_matches (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    device_id         TEXT NOT NULL REFERENCES public.devices(device_id) ON DELETE CASCADE,
    game_name         TEXT NOT NULL DEFAULT '5 CARDS',
    target_score      INTEGER NOT NULL CHECK (target_score > 0 AND target_score <= 100000),
    wrong_show_points INTEGER NOT NULL DEFAULT 50 CHECK (wrong_show_points >= 0 AND wrong_show_points <= 1000),
    date_millis       BIGINT NOT NULL,
    is_finished       BOOLEAN NOT NULL DEFAULT FALSE,
    winner_name       TEXT,
    created_at_millis BIGINT NOT NULL,
    updated_at_millis BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_five_card_matches_device_date
    ON public.five_card_matches (device_id, date_millis DESC);

CREATE INDEX IF NOT EXISTS idx_five_card_matches_device_finished
    ON public.five_card_matches (device_id, is_finished);

CREATE TABLE IF NOT EXISTS public.match_players (
    id           BIGSERIAL PRIMARY KEY,
    match_id     UUID NOT NULL REFERENCES public.five_card_matches(id) ON DELETE CASCADE,
    player_index INTEGER NOT NULL,
    name         TEXT NOT NULL,
    CONSTRAINT uq_match_player_order UNIQUE (match_id, player_index)
);

CREATE INDEX IF NOT EXISTS idx_match_players_match
    ON public.match_players (match_id, player_index);

CREATE TABLE IF NOT EXISTS public.match_round_scores (
    id          BIGSERIAL PRIMARY KEY,
    player_id   BIGINT NOT NULL REFERENCES public.match_players(id) ON DELETE CASCADE,
    round_index INTEGER NOT NULL,
    score_value TEXT,
    CONSTRAINT uq_player_round_order UNIQUE (player_id, round_index)
);

CREATE INDEX IF NOT EXISTS idx_match_round_scores_player
    ON public.match_round_scores (player_id, round_index);

CREATE TABLE IF NOT EXISTS public.five_card_most_wins (
    device_id         TEXT NOT NULL REFERENCES public.devices(device_id) ON DELETE CASCADE,
    player_name_key   TEXT NOT NULL,
    player_name       TEXT NOT NULL,
    wins              INTEGER NOT NULL DEFAULT 0 CHECK (wins >= 0),
    updated_at_millis BIGINT NOT NULL,
    PRIMARY KEY (device_id, player_name_key)
);

CREATE INDEX IF NOT EXISTS idx_five_card_most_wins_rank
    ON public.five_card_most_wins (device_id, wins DESC, player_name ASC);

-- Rummy Tables ---------------------------------------------------------------

CREATE TABLE IF NOT EXISTS public.rummy_matches (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    device_id         TEXT NOT NULL REFERENCES public.devices(device_id) ON DELETE CASCADE,
    game_name         TEXT NOT NULL DEFAULT 'RUMMY',
    target_score      INTEGER NOT NULL CHECK (target_score > 0 AND target_score <= 100000),
    wrong_show_points INTEGER NOT NULL DEFAULT 50 CHECK (wrong_show_points >= 0 AND wrong_show_points <= 1000),
    first_drop_points INTEGER NOT NULL DEFAULT 20 CHECK (first_drop_points >= 0 AND first_drop_points <= 1000),
    next_drop_points  INTEGER NOT NULL DEFAULT 40 CHECK (next_drop_points >= 0 AND next_drop_points <= 1000),
    date_millis       BIGINT NOT NULL,
    is_finished       BOOLEAN NOT NULL DEFAULT FALSE,
    winner_name       TEXT,
    created_at_millis BIGINT NOT NULL,
    updated_at_millis BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_rummy_matches_device_date
    ON public.rummy_matches (device_id, date_millis DESC);

CREATE INDEX IF NOT EXISTS idx_rummy_matches_device_finished
    ON public.rummy_matches (device_id, is_finished);

CREATE TABLE IF NOT EXISTS public.rummy_match_players (
    id           BIGSERIAL PRIMARY KEY,
    match_id     UUID NOT NULL REFERENCES public.rummy_matches(id) ON DELETE CASCADE,
    player_index INTEGER NOT NULL,
    name         TEXT NOT NULL,
    CONSTRAINT uq_rummy_match_player_order UNIQUE (match_id, player_index)
);

CREATE INDEX IF NOT EXISTS idx_rummy_match_players_match
    ON public.rummy_match_players (match_id, player_index);

CREATE TABLE IF NOT EXISTS public.rummy_match_round_scores (
    id          BIGSERIAL PRIMARY KEY,
    player_id   BIGINT NOT NULL REFERENCES public.rummy_match_players(id) ON DELETE CASCADE,
    round_index INTEGER NOT NULL,
    score_value TEXT,
    CONSTRAINT uq_rummy_player_round_order UNIQUE (player_id, round_index)
);

CREATE INDEX IF NOT EXISTS idx_rummy_match_round_scores_player
    ON public.rummy_match_round_scores (player_id, round_index);

CREATE TABLE IF NOT EXISTS public.rummy_most_wins (
    device_id         TEXT NOT NULL REFERENCES public.devices(device_id) ON DELETE CASCADE,
    player_name_key   TEXT NOT NULL,
    player_name       TEXT NOT NULL,
    wins              INTEGER NOT NULL DEFAULT 0 CHECK (wins >= 0),
    updated_at_millis BIGINT NOT NULL,
    PRIMARY KEY (device_id, player_name_key)
);

CREATE INDEX IF NOT EXISTS idx_rummy_most_wins_rank
    ON public.rummy_most_wins (device_id, wins DESC, player_name ASC);

-- 2. Lock Direct Table Access (All reads/writes go through device-scoped RPCs)

ALTER TABLE public.devices ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.five_card_matches ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.match_players ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.match_round_scores ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.five_card_most_wins ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.rummy_matches ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.rummy_match_players ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.rummy_match_round_scores ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.rummy_most_wins ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON public.devices FROM anon, authenticated;
REVOKE ALL ON public.five_card_matches FROM anon, authenticated;
REVOKE ALL ON public.match_players FROM anon, authenticated;
REVOKE ALL ON public.match_round_scores FROM anon, authenticated;
REVOKE ALL ON public.five_card_most_wins FROM anon, authenticated;
REVOKE ALL ON public.rummy_matches FROM anon, authenticated;
REVOKE ALL ON public.rummy_match_players FROM anon, authenticated;
REVOKE ALL ON public.rummy_match_round_scores FROM anon, authenticated;
REVOKE ALL ON public.rummy_most_wins FROM anon, authenticated;

-- 3. Internal JSON Builder Helper --------------------------------------------

CREATE OR REPLACE FUNCTION public.build_five_card_match_json(
    p_match_id UUID,
    p_device_id TEXT
)
RETURNS JSONB
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT jsonb_build_object(
        'id', m.id::text,
        'device_id', m.device_id,
        'game_name', m.game_name,
        'target_score', m.target_score,
        'wrong_show_points', m.wrong_show_points,
        'date_millis', m.date_millis,
        'is_finished', m.is_finished,
        'winner_name', m.winner_name,
        'players', COALESCE((
            SELECT jsonb_agg(
                jsonb_build_object(
                    'name', p.name,
                    'scores', COALESCE((
                        SELECT jsonb_agg(COALESCE(to_jsonb(r.score_value), 'null'::jsonb) ORDER BY r.round_index)
                        FROM public.match_round_scores r
                        WHERE r.player_id = p.id
                    ), '[]'::jsonb)
                )
                ORDER BY p.player_index
            )
            FROM public.match_players p
            WHERE p.match_id = m.id
        ), '[]'::jsonb)
    )
    FROM public.five_card_matches m
    WHERE m.id = p_match_id AND m.device_id = p_device_id;
$$;

REVOKE ALL ON FUNCTION public.build_five_card_match_json(UUID, TEXT) FROM PUBLIC, anon, authenticated;

CREATE OR REPLACE FUNCTION public.sync_five_card_most_wins(
    p_device_id TEXT
)
RETURNS VOID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_now BIGINT := (extract(epoch FROM now()) * 1000)::BIGINT;
BEGIN
    DELETE FROM public.five_card_most_wins
    WHERE device_id = p_device_id;

    INSERT INTO public.five_card_most_wins (
        device_id, player_name_key, player_name, wins, updated_at_millis
    )
    SELECT
        p_device_id,
        lower(trim(m.winner_name)) AS player_name_key,
        MIN(trim(m.winner_name)) AS player_name,
        COUNT(*)::INTEGER AS wins,
        v_now
    FROM public.five_card_matches m
    WHERE m.device_id = p_device_id
      AND m.is_finished = TRUE
      AND m.winner_name IS NOT NULL
      AND trim(m.winner_name) <> ''
      AND lower(trim(m.winner_name)) <> 'no winner'
    GROUP BY lower(trim(m.winner_name));
END;
$$;

REVOKE ALL ON FUNCTION public.sync_five_card_most_wins(TEXT) FROM PUBLIC, anon, authenticated;

CREATE OR REPLACE FUNCTION public.build_rummy_match_json(
    p_match_id UUID,
    p_device_id TEXT
)
RETURNS JSONB
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT jsonb_build_object(
        'id', m.id::text,
        'device_id', m.device_id,
        'game_name', m.game_name,
        'target_score', m.target_score,
        'wrong_show_points', m.wrong_show_points,
        'first_drop_points', m.first_drop_points,
        'next_drop_points', m.next_drop_points,
        'date_millis', m.date_millis,
        'is_finished', m.is_finished,
        'winner_name', m.winner_name,
        'players', COALESCE((
            SELECT jsonb_agg(
                jsonb_build_object(
                    'name', p.name,
                    'scores', COALESCE((
                        SELECT jsonb_agg(COALESCE(to_jsonb(r.score_value), 'null'::jsonb) ORDER BY r.round_index)
                        FROM public.rummy_match_round_scores r
                        WHERE r.player_id = p.id
                    ), '[]'::jsonb)
                )
                ORDER BY p.player_index
            )
            FROM public.rummy_match_players p
            WHERE p.match_id = m.id
        ), '[]'::jsonb)
    )
    FROM public.rummy_matches m
    WHERE m.id = p_match_id AND m.device_id = p_device_id;
$$;

REVOKE ALL ON FUNCTION public.build_rummy_match_json(UUID, TEXT) FROM PUBLIC, anon, authenticated;

CREATE OR REPLACE FUNCTION public.sync_rummy_most_wins(
    p_device_id TEXT
)
RETURNS VOID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_now BIGINT := (extract(epoch FROM now()) * 1000)::BIGINT;
BEGIN
    DELETE FROM public.rummy_most_wins
    WHERE device_id = p_device_id;

    INSERT INTO public.rummy_most_wins (
        device_id, player_name_key, player_name, wins, updated_at_millis
    )
    SELECT
        p_device_id,
        lower(trim(m.winner_name)) AS player_name_key,
        MIN(trim(m.winner_name)) AS player_name,
        COUNT(*)::INTEGER AS wins,
        v_now
    FROM public.rummy_matches m
    WHERE m.device_id = p_device_id
      AND m.is_finished = TRUE
      AND m.winner_name IS NOT NULL
      AND trim(m.winner_name) <> ''
      AND lower(trim(m.winner_name)) <> 'no winner'
    GROUP BY lower(trim(m.winner_name));
END;
$$;

REVOKE ALL ON FUNCTION public.sync_rummy_most_wins(TEXT) FROM PUBLIC, anon, authenticated;

-- 4. Public Device-Scoped RPC Endpoints (/rest/v1/rpc/...) -------------------

DROP FUNCTION IF EXISTS public.register_device(TEXT, TEXT, TEXT);
DROP FUNCTION IF EXISTS public.register_device(TEXT, TEXT, TEXT, TEXT, TEXT, TEXT, TEXT, TEXT, INTEGER, INTEGER);

CREATE OR REPLACE FUNCTION public.register_device(
    p_device_id TEXT,
    p_platform TEXT DEFAULT 'android',
    p_app_version TEXT DEFAULT NULL,
    p_brand TEXT DEFAULT NULL,
    p_manufacturer TEXT DEFAULT NULL,
    p_model TEXT DEFAULT NULL,
    p_phone_name TEXT DEFAULT NULL,
    p_device_type TEXT DEFAULT NULL,
    p_os_version TEXT DEFAULT NULL,
    p_sdk_int INTEGER DEFAULT NULL,
    p_app_build_number INTEGER DEFAULT NULL
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_device_id TEXT := left(trim(COALESCE(p_device_id, '')), 128);
    v_platform TEXT := COALESCE(NULLIF(left(trim(COALESCE(p_platform, 'android')), 32), ''), 'android');
    v_app_version TEXT := NULLIF(left(trim(COALESCE(p_app_version, '')), 32), '');
    v_brand TEXT := NULLIF(left(trim(COALESCE(p_brand, '')), 64), '');
    v_manufacturer TEXT := NULLIF(left(trim(COALESCE(p_manufacturer, '')), 64), '');
    v_model TEXT := NULLIF(left(trim(COALESCE(p_model, '')), 64), '');
    v_phone_name TEXT := NULLIF(left(trim(COALESCE(p_phone_name, '')), 64), '');
    v_device_type TEXT := CASE
        WHEN lower(trim(COALESCE(p_device_type, ''))) IN ('phone', 'tablet')
            THEN lower(trim(p_device_type))
        ELSE NULL
    END;
    v_os_version TEXT := NULLIF(left(trim(COALESCE(p_os_version, '')), 32), '');
    v_sdk_int INTEGER := CASE WHEN p_sdk_int BETWEEN 1 AND 999 THEN p_sdk_int ELSE NULL END;
    v_app_build_number INTEGER := CASE WHEN p_app_build_number BETWEEN 1 AND 2000000000 THEN p_app_build_number ELSE NULL END;
    v_now BIGINT := (extract(epoch FROM now()) * 1000)::BIGINT;
    v_current_exists BOOLEAN := FALSE;
    v_current_match_count INTEGER := 0;
    v_matched_device_id TEXT := NULL;
    v_matched_match_count INTEGER := 0;
    v_has_valid_model BOOLEAN := v_model IS NOT NULL AND lower(v_model) <> 'unknown';
    v_has_valid_phone_name BOOLEAN := v_phone_name IS NOT NULL AND lower(v_phone_name) <> 'unknown';
BEGIN
    IF v_device_id = '' THEN
        RAISE EXCEPTION 'device_id is required' USING ERRCODE = '22023';
    END IF;

    SELECT EXISTS (
        SELECT 1 FROM public.devices d WHERE d.device_id = v_device_id
    ) INTO v_current_exists;

    IF v_current_exists THEN
        SELECT (
            (SELECT COUNT(*)::INTEGER FROM public.five_card_matches m WHERE m.device_id = v_device_id) +
            (SELECT COUNT(*)::INTEGER FROM public.rummy_matches rm WHERE rm.device_id = v_device_id)
        ) INTO v_current_match_count;
    END IF;

    -- When device_id is new (after uninstall/reinstall or reset) or has no saved matches yet,
    -- silently match an existing device by exact phone model + phone name so API data reloads seamlessly.
    IF v_current_match_count = 0 AND v_has_valid_model THEN
        IF v_has_valid_phone_name THEN
            SELECT
                d.device_id,
                (
                    (SELECT COUNT(*)::INTEGER FROM public.five_card_matches m WHERE m.device_id = d.device_id) +
                    (SELECT COUNT(*)::INTEGER FROM public.rummy_matches rm WHERE rm.device_id = d.device_id)
                )
            INTO v_matched_device_id, v_matched_match_count
            FROM public.devices d
            WHERE d.device_id <> v_device_id
              AND d.model IS NOT NULL
              AND d.phone_name IS NOT NULL
              AND lower(trim(d.model)) = lower(v_model)
              AND lower(trim(d.phone_name)) = lower(v_phone_name)
            ORDER BY
                (
                    (SELECT COUNT(*) FROM public.five_card_matches m WHERE m.device_id = d.device_id) +
                    (SELECT COUNT(*) FROM public.rummy_matches rm WHERE rm.device_id = d.device_id)
                ) DESC,
                d.last_seen_millis DESC
            LIMIT 1;
        END IF;

        -- Legacy migration fallback: match previously registered rows that did not have phone_name yet
        IF v_matched_device_id IS NULL AND v_brand IS NOT NULL AND v_manufacturer IS NOT NULL THEN
            SELECT
                d.device_id,
                (
                    (SELECT COUNT(*)::INTEGER FROM public.five_card_matches m WHERE m.device_id = d.device_id) +
                    (SELECT COUNT(*)::INTEGER FROM public.rummy_matches rm WHERE rm.device_id = d.device_id)
                )
            INTO v_matched_device_id, v_matched_match_count
            FROM public.devices d
            WHERE d.device_id <> v_device_id
              AND d.phone_name IS NULL
              AND d.model IS NOT NULL
              AND lower(trim(d.model)) = lower(v_model)
              AND lower(trim(COALESCE(d.brand, ''))) = lower(v_brand)
              AND lower(trim(COALESCE(d.manufacturer, ''))) = lower(v_manufacturer)
            ORDER BY
                (
                    (SELECT COUNT(*) FROM public.five_card_matches m WHERE m.device_id = d.device_id) +
                    (SELECT COUNT(*) FROM public.rummy_matches rm WHERE rm.device_id = d.device_id)
                ) DESC,
                d.last_seen_millis DESC
            LIMIT 1;
        END IF;

        IF v_matched_device_id IS NOT NULL AND (NOT v_current_exists OR v_matched_match_count > 0) THEN
            IF v_current_exists AND v_current_match_count = 0 THEN
                DELETE FROM public.devices WHERE device_id = v_device_id;
            END IF;

            UPDATE public.devices
            SET platform = v_platform,
                app_version = COALESCE(v_app_version, public.devices.app_version),
                brand = COALESCE(v_brand, public.devices.brand),
                manufacturer = COALESCE(v_manufacturer, public.devices.manufacturer),
                model = COALESCE(v_model, public.devices.model),
                phone_name = COALESCE(v_phone_name, public.devices.phone_name),
                device_type = COALESCE(v_device_type, public.devices.device_type),
                os_version = COALESCE(v_os_version, public.devices.os_version),
                sdk_int = COALESCE(v_sdk_int, public.devices.sdk_int),
                app_build_number = COALESCE(v_app_build_number, public.devices.app_build_number),
                last_seen_millis = v_now
            WHERE device_id = v_matched_device_id;

            RETURN jsonb_build_object(
                'device_id', v_matched_device_id,
                'status', 'reconnected',
                'matched_by_phone', TRUE,
                'registered_at_millis', v_now
            );
        END IF;
    END IF;

    INSERT INTO public.devices (
        device_id, platform, app_version, brand, manufacturer, model, phone_name,
        device_type, os_version, sdk_int, app_build_number,
        created_at_millis, last_seen_millis
    )
    VALUES (
        v_device_id, v_platform, v_app_version, v_brand, v_manufacturer, v_model, v_phone_name,
        v_device_type, v_os_version, v_sdk_int, v_app_build_number,
        v_now, v_now
    )
    ON CONFLICT (device_id) DO UPDATE
    SET platform = EXCLUDED.platform,
        app_version = COALESCE(EXCLUDED.app_version, public.devices.app_version),
        brand = COALESCE(EXCLUDED.brand, public.devices.brand),
        manufacturer = COALESCE(EXCLUDED.manufacturer, public.devices.manufacturer),
        model = COALESCE(EXCLUDED.model, public.devices.model),
        phone_name = COALESCE(EXCLUDED.phone_name, public.devices.phone_name),
        device_type = COALESCE(EXCLUDED.device_type, public.devices.device_type),
        os_version = COALESCE(EXCLUDED.os_version, public.devices.os_version),
        sdk_int = COALESCE(EXCLUDED.sdk_int, public.devices.sdk_int),
        app_build_number = COALESCE(EXCLUDED.app_build_number, public.devices.app_build_number),
        last_seen_millis = EXCLUDED.last_seen_millis;

    RETURN jsonb_build_object(
        'device_id', v_device_id,
        'status', 'registered',
        'matched_by_phone', FALSE,
        'registered_at_millis', v_now
    );
END;
$$;

CREATE OR REPLACE FUNCTION public.list_five_card_matches(
    p_device_id TEXT
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_device_id TEXT := left(trim(COALESCE(p_device_id, '')), 128);
    v_result JSONB;
BEGIN
    IF v_device_id = '' THEN
        RAISE EXCEPTION 'device_id is required' USING ERRCODE = '22023';
    END IF;

    SELECT COALESCE(
        jsonb_agg(public.build_five_card_match_json(m.id, v_device_id) ORDER BY m.date_millis DESC),
        '[]'::jsonb
    )
    INTO v_result
    FROM public.five_card_matches m
    WHERE m.device_id = v_device_id;

    RETURN v_result;
END;
$$;

CREATE OR REPLACE FUNCTION public.create_five_card_match(
    p_device_id TEXT,
    p_target_score INTEGER,
    p_wrong_show_points INTEGER DEFAULT 50,
    p_date_millis BIGINT DEFAULT NULL
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_device_id TEXT := left(trim(COALESCE(p_device_id, '')), 128);
    v_now BIGINT := (extract(epoch FROM now()) * 1000)::BIGINT;
    v_date_millis BIGINT := COALESCE(p_date_millis, v_now);
    v_match_id UUID := gen_random_uuid();
BEGIN
    IF v_device_id = '' THEN
        RAISE EXCEPTION 'device_id is required' USING ERRCODE = '22023';
    END IF;
    IF p_target_score IS NULL OR p_target_score < 1 OR p_target_score > 100000 THEN
        RAISE EXCEPTION 'target_score must be between 1 and 100000' USING ERRCODE = '22023';
    END IF;
    IF p_wrong_show_points IS NULL OR p_wrong_show_points < 0 OR p_wrong_show_points > 1000 THEN
        RAISE EXCEPTION 'wrong_show_points must be between 0 and 1000' USING ERRCODE = '22023';
    END IF;

    INSERT INTO public.devices (device_id, platform, created_at_millis, last_seen_millis)
    VALUES (v_device_id, 'android', v_now, v_now)
    ON CONFLICT (device_id) DO UPDATE
    SET last_seen_millis = EXCLUDED.last_seen_millis;

    INSERT INTO public.five_card_matches (
        id, device_id, game_name, target_score, wrong_show_points,
        date_millis, is_finished, winner_name, created_at_millis, updated_at_millis
    )
    VALUES (
        v_match_id, v_device_id, '5 CARDS', p_target_score, p_wrong_show_points,
        v_date_millis, FALSE, NULL, v_now, v_now
    );

    RETURN public.build_five_card_match_json(v_match_id, v_device_id);
END;
$$;

CREATE OR REPLACE FUNCTION public.get_five_card_match(
    p_device_id TEXT,
    p_match_id UUID
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_device_id TEXT := left(trim(COALESCE(p_device_id, '')), 128);
    v_match_json JSONB;
BEGIN
    IF v_device_id = '' OR p_match_id IS NULL THEN
        RAISE EXCEPTION 'device_id and match_id are required' USING ERRCODE = '22023';
    END IF;

    v_match_json := public.build_five_card_match_json(p_match_id, v_device_id);
    IF v_match_json IS NULL THEN
        RAISE EXCEPTION 'Match not found' USING ERRCODE = 'P0002';
    END IF;

    RETURN v_match_json;
END;
$$;

CREATE OR REPLACE FUNCTION public.update_five_card_match(
    p_device_id TEXT,
    p_match_id UUID,
    p_target_score INTEGER,
    p_wrong_show_points INTEGER,
    p_players JSONB,
    p_is_finished BOOLEAN DEFAULT FALSE,
    p_winner_name TEXT DEFAULT NULL
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_device_id TEXT := left(trim(COALESCE(p_device_id, '')), 128);
    v_now BIGINT := (extract(epoch FROM now()) * 1000)::BIGINT;
    v_winner TEXT := NULLIF(left(trim(COALESCE(p_winner_name, '')), 60), '');
    v_player RECORD;
    v_player_id BIGINT;
    v_player_name TEXT;
BEGIN
    IF v_device_id = '' OR p_match_id IS NULL THEN
        RAISE EXCEPTION 'device_id and match_id are required' USING ERRCODE = '22023';
    END IF;
    IF p_target_score IS NULL OR p_target_score < 1 OR p_target_score > 100000 THEN
        RAISE EXCEPTION 'target_score must be between 1 and 100000' USING ERRCODE = '22023';
    END IF;
    IF p_wrong_show_points IS NULL OR p_wrong_show_points < 0 OR p_wrong_show_points > 1000 THEN
        RAISE EXCEPTION 'wrong_show_points must be between 0 and 1000' USING ERRCODE = '22023';
    END IF;
    IF p_players IS NULL OR jsonb_typeof(p_players) <> 'array' THEN
        RAISE EXCEPTION 'players must be a JSON array' USING ERRCODE = '22023';
    END IF;

    UPDATE public.five_card_matches
    SET target_score = p_target_score,
        wrong_show_points = p_wrong_show_points,
        is_finished = COALESCE(p_is_finished, FALSE),
        winner_name = v_winner,
        updated_at_millis = v_now
    WHERE id = p_match_id AND device_id = v_device_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Match not found' USING ERRCODE = 'P0002';
    END IF;

    DELETE FROM public.match_players WHERE match_id = p_match_id;

    FOR v_player IN
        SELECT elem.value AS obj, (elem.ordinality - 1)::INTEGER AS idx
        FROM jsonb_array_elements(p_players) WITH ORDINALITY AS elem(value, ordinality)
        WHERE elem.ordinality <= 15
    LOOP
        v_player_name := COALESCE(NULLIF(left(trim(COALESCE(v_player.obj->>'name', '')), 50), ''), 'Player');
        INSERT INTO public.match_players (match_id, player_index, name)
        VALUES (p_match_id, v_player.idx, v_player_name)
        RETURNING id INTO v_player_id;

        IF jsonb_typeof(v_player.obj->'scores') = 'array' THEN
            INSERT INTO public.match_round_scores (player_id, round_index, score_value)
            SELECT
                v_player_id,
                (s.ordinality - 1)::INTEGER,
                CASE
                    WHEN jsonb_typeof(s.value) = 'string'
                        THEN NULLIF(left(trim(s.value #>> '{}'), 16), '')
                    ELSE NULL
                END
            FROM jsonb_array_elements(v_player.obj->'scores') WITH ORDINALITY AS s(value, ordinality)
            WHERE s.ordinality <= 100;
        END IF;
    END LOOP;

    PERFORM public.sync_five_card_most_wins(v_device_id);

    RETURN public.build_five_card_match_json(p_match_id, v_device_id);
END;
$$;

CREATE OR REPLACE FUNCTION public.finish_five_card_match(
    p_device_id TEXT,
    p_match_id UUID,
    p_wrong_show_points INTEGER,
    p_players JSONB,
    p_winner_name TEXT DEFAULT NULL
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_device_id TEXT := left(trim(COALESCE(p_device_id, '')), 128);
    v_target_score INTEGER;
    v_winner TEXT := COALESCE(NULLIF(left(trim(COALESCE(p_winner_name, '')), 60), ''), 'No Winner');
BEGIN
    SELECT target_score INTO v_target_score
    FROM public.five_card_matches
    WHERE id = p_match_id AND device_id = v_device_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Match not found' USING ERRCODE = 'P0002';
    END IF;

    RETURN public.update_five_card_match(
        p_device_id := v_device_id,
        p_match_id := p_match_id,
        p_target_score := v_target_score,
        p_wrong_show_points := p_wrong_show_points,
        p_players := p_players,
        p_is_finished := TRUE,
        p_winner_name := v_winner
    );
END;
$$;

CREATE OR REPLACE FUNCTION public.delete_five_card_match(
    p_device_id TEXT,
    p_match_id UUID
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_device_id TEXT := left(trim(COALESCE(p_device_id, '')), 128);
BEGIN
    IF v_device_id = '' OR p_match_id IS NULL THEN
        RAISE EXCEPTION 'device_id and match_id are required' USING ERRCODE = '22023';
    END IF;

    DELETE FROM public.five_card_matches
    WHERE id = p_match_id AND device_id = v_device_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Match not found' USING ERRCODE = 'P0002';
    END IF;

    PERFORM public.sync_five_card_most_wins(v_device_id);

    RETURN jsonb_build_object('deleted', TRUE, 'match_id', p_match_id::text);
END;
$$;

CREATE OR REPLACE FUNCTION public.get_five_card_leaderboard(
    p_device_id TEXT,
    p_limit INTEGER DEFAULT 5
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_device_id TEXT := left(trim(COALESCE(p_device_id, '')), 128);
    v_limit INTEGER := LEAST(GREATEST(COALESCE(p_limit, 5), 1), 25);
    v_result JSONB;
BEGIN
    IF v_device_id = '' THEN
        RAISE EXCEPTION 'device_id is required' USING ERRCODE = '22023';
    END IF;

    PERFORM public.sync_five_card_most_wins(v_device_id);

    SELECT COALESCE(jsonb_agg(row_obj), '[]'::jsonb)
    INTO v_result
    FROM (
        SELECT jsonb_build_object(
            'winner_name', w.player_name,
            'wins', w.wins
        ) AS row_obj
        FROM public.five_card_most_wins w
        WHERE w.device_id = v_device_id
          AND w.wins > 0
        ORDER BY w.wins DESC, w.player_name ASC
        LIMIT v_limit
    ) sub;

    RETURN v_result;
END;
$$;

-- 5. Rummy Device-Scoped RPC Endpoints (/rest/v1/rpc/...) --------------------

CREATE OR REPLACE FUNCTION public.list_rummy_matches(
    p_device_id TEXT
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_device_id TEXT := left(trim(COALESCE(p_device_id, '')), 128);
    v_result JSONB;
BEGIN
    IF v_device_id = '' THEN
        RAISE EXCEPTION 'device_id is required' USING ERRCODE = '22023';
    END IF;

    SELECT COALESCE(
        jsonb_agg(public.build_rummy_match_json(m.id, v_device_id) ORDER BY m.date_millis DESC),
        '[]'::jsonb
    )
    INTO v_result
    FROM public.rummy_matches m
    WHERE m.device_id = v_device_id;

    RETURN v_result;
END;
$$;

CREATE OR REPLACE FUNCTION public.create_rummy_match(
    p_device_id TEXT,
    p_target_score INTEGER,
    p_wrong_show_points INTEGER DEFAULT 50,
    p_first_drop_points INTEGER DEFAULT 20,
    p_next_drop_points INTEGER DEFAULT 40,
    p_date_millis BIGINT DEFAULT NULL
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_device_id TEXT := left(trim(COALESCE(p_device_id, '')), 128);
    v_now BIGINT := (extract(epoch FROM now()) * 1000)::BIGINT;
    v_date_millis BIGINT := COALESCE(p_date_millis, v_now);
    v_match_id UUID := gen_random_uuid();
BEGIN
    IF v_device_id = '' THEN
        RAISE EXCEPTION 'device_id is required' USING ERRCODE = '22023';
    END IF;
    IF p_target_score IS NULL OR p_target_score < 1 OR p_target_score > 100000 THEN
        RAISE EXCEPTION 'target_score must be between 1 and 100000' USING ERRCODE = '22023';
    END IF;
    IF p_wrong_show_points IS NULL OR p_wrong_show_points < 0 OR p_wrong_show_points > 1000 THEN
        RAISE EXCEPTION 'wrong_show_points must be between 0 and 1000' USING ERRCODE = '22023';
    END IF;
    IF p_first_drop_points IS NULL OR p_first_drop_points < 0 OR p_first_drop_points > 1000 THEN
        RAISE EXCEPTION 'first_drop_points must be between 0 and 1000' USING ERRCODE = '22023';
    END IF;
    IF p_next_drop_points IS NULL OR p_next_drop_points < 0 OR p_next_drop_points > 1000 THEN
        RAISE EXCEPTION 'next_drop_points must be between 0 and 1000' USING ERRCODE = '22023';
    END IF;

    INSERT INTO public.devices (device_id, platform, created_at_millis, last_seen_millis)
    VALUES (v_device_id, 'android', v_now, v_now)
    ON CONFLICT (device_id) DO UPDATE
    SET last_seen_millis = EXCLUDED.last_seen_millis;

    INSERT INTO public.rummy_matches (
        id, device_id, game_name, target_score, wrong_show_points,
        first_drop_points, next_drop_points,
        date_millis, is_finished, winner_name, created_at_millis, updated_at_millis
    )
    VALUES (
        v_match_id, v_device_id, 'RUMMY', p_target_score, p_wrong_show_points,
        p_first_drop_points, p_next_drop_points,
        v_date_millis, FALSE, NULL, v_now, v_now
    );

    RETURN public.build_rummy_match_json(v_match_id, v_device_id);
END;
$$;

CREATE OR REPLACE FUNCTION public.get_rummy_match(
    p_device_id TEXT,
    p_match_id UUID
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_device_id TEXT := left(trim(COALESCE(p_device_id, '')), 128);
    v_match_json JSONB;
BEGIN
    IF v_device_id = '' OR p_match_id IS NULL THEN
        RAISE EXCEPTION 'device_id and match_id are required' USING ERRCODE = '22023';
    END IF;

    v_match_json := public.build_rummy_match_json(p_match_id, v_device_id);
    IF v_match_json IS NULL THEN
        RAISE EXCEPTION 'Match not found' USING ERRCODE = 'P0002';
    END IF;

    RETURN v_match_json;
END;
$$;

CREATE OR REPLACE FUNCTION public.update_rummy_match(
    p_device_id TEXT,
    p_match_id UUID,
    p_target_score INTEGER,
    p_wrong_show_points INTEGER,
    p_first_drop_points INTEGER,
    p_next_drop_points INTEGER,
    p_players JSONB,
    p_is_finished BOOLEAN DEFAULT FALSE,
    p_winner_name TEXT DEFAULT NULL
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_device_id TEXT := left(trim(COALESCE(p_device_id, '')), 128);
    v_now BIGINT := (extract(epoch FROM now()) * 1000)::BIGINT;
    v_winner TEXT := NULLIF(left(trim(COALESCE(p_winner_name, '')), 60), '');
    v_player RECORD;
    v_player_id BIGINT;
    v_player_name TEXT;
BEGIN
    IF v_device_id = '' OR p_match_id IS NULL THEN
        RAISE EXCEPTION 'device_id and match_id are required' USING ERRCODE = '22023';
    END IF;
    IF p_target_score IS NULL OR p_target_score < 1 OR p_target_score > 100000 THEN
        RAISE EXCEPTION 'target_score must be between 1 and 100000' USING ERRCODE = '22023';
    END IF;
    IF p_wrong_show_points IS NULL OR p_wrong_show_points < 0 OR p_wrong_show_points > 1000 THEN
        RAISE EXCEPTION 'wrong_show_points must be between 0 and 1000' USING ERRCODE = '22023';
    END IF;
    IF p_first_drop_points IS NULL OR p_first_drop_points < 0 OR p_first_drop_points > 1000 THEN
        RAISE EXCEPTION 'first_drop_points must be between 0 and 1000' USING ERRCODE = '22023';
    END IF;
    IF p_next_drop_points IS NULL OR p_next_drop_points < 0 OR p_next_drop_points > 1000 THEN
        RAISE EXCEPTION 'next_drop_points must be between 0 and 1000' USING ERRCODE = '22023';
    END IF;
    IF p_players IS NULL OR jsonb_typeof(p_players) <> 'array' THEN
        RAISE EXCEPTION 'players must be a JSON array' USING ERRCODE = '22023';
    END IF;

    UPDATE public.rummy_matches
    SET target_score = p_target_score,
        wrong_show_points = p_wrong_show_points,
        first_drop_points = p_first_drop_points,
        next_drop_points = p_next_drop_points,
        is_finished = COALESCE(p_is_finished, FALSE),
        winner_name = v_winner,
        updated_at_millis = v_now
    WHERE id = p_match_id AND device_id = v_device_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Match not found' USING ERRCODE = 'P0002';
    END IF;

    DELETE FROM public.rummy_match_players WHERE match_id = p_match_id;

    FOR v_player IN
        SELECT elem.value AS obj, (elem.ordinality - 1)::INTEGER AS idx
        FROM jsonb_array_elements(p_players) WITH ORDINALITY AS elem(value, ordinality)
        WHERE elem.ordinality <= 15
    LOOP
        v_player_name := COALESCE(NULLIF(left(trim(COALESCE(v_player.obj->>'name', '')), 50), ''), 'Player');
        INSERT INTO public.rummy_match_players (match_id, player_index, name)
        VALUES (p_match_id, v_player.idx, v_player_name)
        RETURNING id INTO v_player_id;

        IF jsonb_typeof(v_player.obj->'scores') = 'array' THEN
            INSERT INTO public.rummy_match_round_scores (player_id, round_index, score_value)
            SELECT
                v_player_id,
                (s.ordinality - 1)::INTEGER,
                CASE
                    WHEN jsonb_typeof(s.value) = 'string'
                        THEN NULLIF(left(trim(s.value #>> '{}'), 16), '')
                    ELSE NULL
                END
            FROM jsonb_array_elements(v_player.obj->'scores') WITH ORDINALITY AS s(value, ordinality)
            WHERE s.ordinality <= 100;
        END IF;
    END LOOP;

    PERFORM public.sync_rummy_most_wins(v_device_id);

    RETURN public.build_rummy_match_json(p_match_id, v_device_id);
END;
$$;

CREATE OR REPLACE FUNCTION public.finish_rummy_match(
    p_device_id TEXT,
    p_match_id UUID,
    p_wrong_show_points INTEGER,
    p_first_drop_points INTEGER,
    p_next_drop_points INTEGER,
    p_players JSONB,
    p_winner_name TEXT DEFAULT NULL
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_device_id TEXT := left(trim(COALESCE(p_device_id, '')), 128);
    v_target_score INTEGER;
    v_winner TEXT := COALESCE(NULLIF(left(trim(COALESCE(p_winner_name, '')), 60), ''), 'No Winner');
BEGIN
    SELECT target_score INTO v_target_score
    FROM public.rummy_matches
    WHERE id = p_match_id AND device_id = v_device_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Match not found' USING ERRCODE = 'P0002';
    END IF;

    RETURN public.update_rummy_match(
        p_device_id := v_device_id,
        p_match_id := p_match_id,
        p_target_score := v_target_score,
        p_wrong_show_points := p_wrong_show_points,
        p_first_drop_points := p_first_drop_points,
        p_next_drop_points := p_next_drop_points,
        p_players := p_players,
        p_is_finished := TRUE,
        p_winner_name := v_winner
    );
END;
$$;

CREATE OR REPLACE FUNCTION public.delete_rummy_match(
    p_device_id TEXT,
    p_match_id UUID
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_device_id TEXT := left(trim(COALESCE(p_device_id, '')), 128);
BEGIN
    IF v_device_id = '' OR p_match_id IS NULL THEN
        RAISE EXCEPTION 'device_id and match_id are required' USING ERRCODE = '22023';
    END IF;

    DELETE FROM public.rummy_matches
    WHERE id = p_match_id AND device_id = v_device_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Match not found' USING ERRCODE = 'P0002';
    END IF;

    PERFORM public.sync_rummy_most_wins(v_device_id);

    RETURN jsonb_build_object('deleted', TRUE, 'match_id', p_match_id::text);
END;
$$;

CREATE OR REPLACE FUNCTION public.get_rummy_leaderboard(
    p_device_id TEXT,
    p_limit INTEGER DEFAULT 5
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_device_id TEXT := left(trim(COALESCE(p_device_id, '')), 128);
    v_limit INTEGER := LEAST(GREATEST(COALESCE(p_limit, 5), 1), 25);
    v_result JSONB;
BEGIN
    IF v_device_id = '' THEN
        RAISE EXCEPTION 'device_id is required' USING ERRCODE = '22023';
    END IF;

    PERFORM public.sync_rummy_most_wins(v_device_id);

    SELECT COALESCE(jsonb_agg(row_obj), '[]'::jsonb)
    INTO v_result
    FROM (
        SELECT jsonb_build_object(
            'winner_name', w.player_name,
            'wins', w.wins
        ) AS row_obj
        FROM public.rummy_most_wins w
        WHERE w.device_id = v_device_id
          AND w.wins > 0
        ORDER BY w.wins DESC, w.player_name ASC
        LIMIT v_limit
    ) sub;

    RETURN v_result;
END;
$$;

GRANT EXECUTE ON FUNCTION public.register_device(TEXT, TEXT, TEXT, TEXT, TEXT, TEXT, TEXT, TEXT, TEXT, INTEGER, INTEGER) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.list_five_card_matches(TEXT) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.create_five_card_match(TEXT, INTEGER, INTEGER, BIGINT) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.get_five_card_match(TEXT, UUID) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.update_five_card_match(TEXT, UUID, INTEGER, INTEGER, JSONB, BOOLEAN, TEXT) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.finish_five_card_match(TEXT, UUID, INTEGER, JSONB, TEXT) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.delete_five_card_match(TEXT, UUID) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.get_five_card_leaderboard(TEXT, INTEGER) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.list_rummy_matches(TEXT) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.create_rummy_match(TEXT, INTEGER, INTEGER, INTEGER, INTEGER, BIGINT) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.get_rummy_match(TEXT, UUID) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.update_rummy_match(TEXT, UUID, INTEGER, INTEGER, INTEGER, INTEGER, JSONB, BOOLEAN, TEXT) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.finish_rummy_match(TEXT, UUID, INTEGER, INTEGER, INTEGER, JSONB, TEXT) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.delete_rummy_match(TEXT, UUID) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.get_rummy_leaderboard(TEXT, INTEGER) TO anon, authenticated;

-- ============================================================================
-- 8. PER-DEVICE ISOLATED "NIHAL" AI AGENT PROFILE & CONVERSATION MEMORY
-- Strictly isolated per device_id. NEVER reads match or score tables.
-- ============================================================================

CREATE TABLE IF NOT EXISTS public.ai_agent_profiles (
    device_id          TEXT PRIMARY KEY REFERENCES public.devices(device_id) ON DELETE CASCADE,
    agent_name         TEXT NOT NULL DEFAULT 'Nihal',
    voice_wake_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    auto_speak_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.ai_agent_messages (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    device_id         TEXT NOT NULL REFERENCES public.devices(device_id) ON DELETE CASCADE,
    role              TEXT NOT NULL CHECK (role IN ('user', 'assistant')),
    content           TEXT NOT NULL CHECK (char_length(content) <= 2000),
    action_tag        TEXT,
    created_at_millis BIGINT NOT NULL,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_ai_agent_messages_device_created
    ON public.ai_agent_messages (device_id, created_at_millis DESC);

ALTER TABLE public.ai_agent_profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.ai_agent_messages ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON public.ai_agent_profiles FROM anon, authenticated;
REVOKE ALL ON public.ai_agent_messages FROM anon, authenticated;

CREATE OR REPLACE FUNCTION public.get_agent_profile_and_history(
    p_device_id TEXT,
    p_limit INTEGER DEFAULT 30
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_device_id TEXT := left(trim(COALESCE(p_device_id, '')), 128);
    v_limit INTEGER := LEAST(GREATEST(COALESCE(p_limit, 30), 1), 60);
    v_now BIGINT := (extract(epoch FROM NOW()) * 1000)::BIGINT;
    v_profile public.ai_agent_profiles%ROWTYPE;
    v_messages JSONB;
BEGIN
    IF v_device_id = '' THEN
        RAISE EXCEPTION 'device_id is required' USING ERRCODE = '22023';
    END IF;

    INSERT INTO public.devices (device_id, platform, created_at_millis, last_seen_millis)
    VALUES (v_device_id, 'android', v_now, v_now)
    ON CONFLICT (device_id) DO UPDATE
    SET last_seen_millis = EXCLUDED.last_seen_millis;

    INSERT INTO public.ai_agent_profiles (device_id)
    VALUES (v_device_id)
    ON CONFLICT (device_id) DO NOTHING;

    SELECT * INTO v_profile
    FROM public.ai_agent_profiles
    WHERE device_id = v_device_id;

    SELECT COALESCE(jsonb_agg(msg_obj ORDER BY created_at_millis ASC), '[]'::jsonb)
    INTO v_messages
    FROM (
        SELECT
            created_at_millis,
            jsonb_build_object(
                'id', id::text,
                'role', role,
                'content', content,
                'action_tag', action_tag,
                'created_at_millis', created_at_millis
            ) AS msg_obj
        FROM public.ai_agent_messages
        WHERE device_id = v_device_id
        ORDER BY created_at_millis DESC
        LIMIT v_limit
    ) recent;

    RETURN jsonb_build_object(
        'device_id', v_profile.device_id,
        'agent_name', v_profile.agent_name,
        'voice_wake_enabled', v_profile.voice_wake_enabled,
        'auto_speak_enabled', v_profile.auto_speak_enabled,
        'messages', v_messages
    );
END;
$$;

CREATE OR REPLACE FUNCTION public.save_agent_message(
    p_device_id TEXT,
    p_role TEXT,
    p_content TEXT,
    p_action_tag TEXT DEFAULT NULL,
    p_created_at_millis BIGINT DEFAULT NULL
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_device_id TEXT := left(trim(COALESCE(p_device_id, '')), 128);
    v_role TEXT := lower(trim(COALESCE(p_role, 'user')));
    v_content TEXT := left(trim(COALESCE(p_content, '')), 2000);
    v_action TEXT := NULLIF(left(trim(COALESCE(p_action_tag, '')), 64), '');
    v_now BIGINT := (extract(epoch FROM NOW()) * 1000)::BIGINT;
    v_ts BIGINT := COALESCE(p_created_at_millis, v_now);
    v_id UUID;
BEGIN
    IF v_device_id = '' OR v_content = '' THEN
        RAISE EXCEPTION 'device_id and content are required' USING ERRCODE = '22023';
    END IF;
    IF v_role NOT IN ('user', 'assistant') THEN
        v_role := 'assistant';
    END IF;

    INSERT INTO public.devices (device_id, platform, created_at_millis, last_seen_millis)
    VALUES (v_device_id, 'android', v_now, v_now)
    ON CONFLICT (device_id) DO UPDATE
    SET last_seen_millis = EXCLUDED.last_seen_millis;

    INSERT INTO public.ai_agent_profiles (device_id)
    VALUES (v_device_id)
    ON CONFLICT (device_id) DO NOTHING;

    INSERT INTO public.ai_agent_messages (device_id, role, content, action_tag, created_at_millis)
    VALUES (v_device_id, v_role, v_content, v_action, v_ts)
    RETURNING id INTO v_id;

    -- Keep latest 80 messages per device to keep each personal agent fast and lightweight
    DELETE FROM public.ai_agent_messages
    WHERE device_id = v_device_id
      AND id NOT IN (
          SELECT id FROM public.ai_agent_messages
          WHERE device_id = v_device_id
          ORDER BY created_at_millis DESC
          LIMIT 80
      );

    RETURN jsonb_build_object(
        'id', v_id::text,
        'role', v_role,
        'content', v_content,
        'action_tag', v_action,
        'created_at_millis', v_ts
    );
END;
$$;

CREATE OR REPLACE FUNCTION public.update_agent_preferences(
    p_device_id TEXT,
    p_voice_wake_enabled BOOLEAN,
    p_auto_speak_enabled BOOLEAN
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_device_id TEXT := left(trim(COALESCE(p_device_id, '')), 128);
    v_now BIGINT := (extract(epoch FROM NOW()) * 1000)::BIGINT;
BEGIN
    IF v_device_id = '' THEN
        RAISE EXCEPTION 'device_id is required' USING ERRCODE = '22023';
    END IF;

    INSERT INTO public.devices (device_id, platform, created_at_millis, last_seen_millis)
    VALUES (v_device_id, 'android', v_now, v_now)
    ON CONFLICT (device_id) DO UPDATE
    SET last_seen_millis = EXCLUDED.last_seen_millis;

    INSERT INTO public.ai_agent_profiles (device_id, voice_wake_enabled, auto_speak_enabled, updated_at)
    VALUES (v_device_id, COALESCE(p_voice_wake_enabled, TRUE), COALESCE(p_auto_speak_enabled, TRUE), NOW())
    ON CONFLICT (device_id) DO UPDATE SET
        voice_wake_enabled = EXCLUDED.voice_wake_enabled,
        auto_speak_enabled = EXCLUDED.auto_speak_enabled,
        updated_at = NOW();

    RETURN public.get_agent_profile_and_history(v_device_id, 30);
END;
$$;

CREATE OR REPLACE FUNCTION public.clear_agent_history(
    p_device_id TEXT
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_device_id TEXT := left(trim(COALESCE(p_device_id, '')), 128);
BEGIN
    IF v_device_id = '' THEN
        RAISE EXCEPTION 'device_id is required' USING ERRCODE = '22023';
    END IF;

    DELETE FROM public.ai_agent_messages
    WHERE device_id = v_device_id;

    RETURN jsonb_build_object('cleared', TRUE);
END;
$$;

GRANT EXECUTE ON FUNCTION public.get_agent_profile_and_history(TEXT, INTEGER) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.save_agent_message(TEXT, TEXT, TEXT, TEXT, BIGINT) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.update_agent_preferences(TEXT, BOOLEAN, BOOLEAN) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.clear_agent_history(TEXT) TO anon, authenticated;

