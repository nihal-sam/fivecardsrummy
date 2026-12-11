# Five Cards Live Supabase Backend

The **5 Cards** mode connects live over HTTPS to **Supabase** (`https://gbyshdxpqxbfwxxwvnus.supabase.co`) using the silent Firebase Device ID (with zero login required). **Rummy** stays local on-device.

## 1. Apply the Supabase SQL Schema (One-Time Setup)

1. Open your project in the [Supabase Dashboard](https://supabase.com/dashboard/project/gbyshdxpqxbfwxxwvnus).
2. Open **SQL Editor → New query**.
3. Copy the entire contents of `backend/supabase_schema.sql` and click **Run**.

This creates:
- `devices`, `five_card_matches`, `match_players`, and `match_round_scores` tables with Row-Level Security enabled (direct un-scoped table reads/writes blocked for `anon`).
- Device-scoped PostgreSQL RPC endpoints under `/rest/v1/rpc/...`:
  - `register_device`
  - `list_five_card_matches`
  - `create_five_card_match`
  - `get_five_card_match`
  - `update_five_card_match`
  - `finish_five_card_match`
  - `delete_five_card_match`
  - `get_five_card_leaderboard`

## 2. Configure `SUPABASE_ANON_KEY` in AI Studio Secrets

Add `SUPABASE_ANON_KEY` (your public `anon` or `sb_publishable_...` key) in the **AI Studio Secrets** panel. The Secrets Gradle Plugin injects it into `BuildConfig.SUPABASE_ANON_KEY` at build time without storing keys in source control.

*(The legacy Python FastAPI alternative in `backend/main.py` remains available if you ever choose to self-host separately.)*
