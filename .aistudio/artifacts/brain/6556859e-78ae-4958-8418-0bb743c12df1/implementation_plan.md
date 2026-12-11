# Rummy Drop Controls & 15-Player Match Setup

This update introduces authentic Rummy drop scoring (**First Drop** at 20 points and **Next Drop** at 40 points) right beside **Show** and **Wrong Show**, raises the Rummy per-round hand cap to 80 points with customizable drop values, and upgrades player creation across both **Rummy** and **5 Cards** to a numeric input box supporting up to **15 players**.

---

## User Review & Critical Decisions

> [!IMPORTANT]
> The following decisions were confirmed during clarification and govern this plan:
> - **Player Count Input (1–15)**: Placed inside the **Add Players** dialog immediately after setting target points (and reused when adding players mid-match) for both **Rummy** and **5 Cards**.
> - **Multiple Drops Per Round**: Any active player who has not yet dropped in the current round can independently take **First Drop** (20 pts) or **Next Drop** (40 pts) before someone declares **Show**.
> - **Customizable Rules & Rummy Hand Cap**: Both **First Drop** and **Next Drop** point values are editable from the Rummy match options menu, and Rummy allows manual round scores up to **80 points** (while **5 Cards** keeps its **50-point** round cap).

> [!NOTE]
> **5 Cards Cloud Sync Note (11–15 Players)**: Rummy saves locally on-device so 15 players work immediately. For **5 Cards**, the live Supabase backend RPC currently caps stored players at 10 per match (`elem.ordinality <= 10`). During execution, the app client and schema script will both be raised to **15 players**, and a short SQL snippet will be provided so you can run it once in the Supabase SQL Editor to unlock saving 11–15 players in the cloud.

---

## 1. Overview & Core Concept

- **What It Does**:
  - **Rummy Drop System**: During any live Rummy round, players with weak hands can drop early using **First Drop (20)** or **Next Drop (40)** before anyone declares **Show**. When a remaining player finishes their hand and taps **Show**, they receive **0 points (`S`)**, previously dropped players stay locked at their drop penalties, and only the remaining active players enter their hand scores (up to **80 points**).
  - **Flexible 15-Player Setup**: Immediately after creating a match with target points in either **Rummy** or **5 Cards**, the scorekeeper enters any number from **1 to 15** into a clean numeric input box and fills in player names in a scrollable list.
- **Target Audience**: Groups of friends and family playing casual or large-table Indian Rummy and 5 Cards sessions (from 2-player duels up to 15-player party tables).
- **Key Value**: Eliminates manual math for early and middle drops, prevents accidental overwriting of dropped players after a Show or Wrong Show, and removes the old 5-player Rummy and 10-player 5 Cards limits.

---

## 2. User Experience & Visual Design

### Key User Flows

1. **Create Match & Add Up to 15 Players (Both Rummy & 5 Cards)**:
   - User taps **New Game**, enters Target Points (e.g., `201`), and taps **Create Match**.
   - On the score screen, tapping **Add Player** opens the upgraded **Add Players** dialog.
   - **Step 1 (Count Input)**: Displays a large centered numeric input field (`1` to remaining capacity, up to `15`), quick-tap chips (`2`, `4`, `5`, `6`, `10`, `15` filtered to available slots), inline range validation, and a gold **Continue** button.
   - **Step 2 (Names List)**: Displays a keyboard-aware scrollable list of `N` player name inputs with `Next`/`Done` keyboard flow and an **ADD** action in the header.
2. **Live Rummy Round With Drops & Show**:
   - **Early / Middle Drops**: Before anyone declares **Show**, the scorekeeper taps **FIRST DROP (20)** or **NEXT DROP (40)** and selects the dropping player from the modal (showing only active, non-dropped players for the current round).
   - That player's current-round cell locks immediately with a styled **`FD`** (amber) or **`ND`** (deep orange) badge, their running total increases by 20 or 40, and an elimination check fires if they hit or exceed the target score.
   - A subtle round status banner appears whenever drops are recorded in an unshown round (e.g., *"Round 1 • 2 dropped — tap SHOW to finish round"*).
   - **Show**: When a remaining player completes Rummy and taps **SHOW**, the picker lists only active players who haven't dropped this round. Selecting the winner places **`S`** (0 pts) in the same round column and unlocks numeric entry (0–80) **only** for the non-dropped, non-showing active players.
   - **Wrong Show**: Selecting a non-dropped player for **WRONG SHOW** assigns **`WS`** to them, preserves any existing **`FD`** / **`ND`** drops in that round, and fills **`0`** for the remaining non-dropped players.
3. **Customizing Drop Points & Undoing Mistakes**:
   - From the Rummy match options menu (`⋮`), selecting **Edit Drop Points** opens a two-field dialog to adjust **First Drop** and **Next Drop** values; saving immediately updates button labels and recalculates player totals.
   - Selecting **Undo** clears pending drops in the current unshown round first (if any exist), or rolls back the last completed round cleanly.

### Visual Identity & Theme

- **Aesthetic Direction**: Luxury dark casino elegance consistent with the existing app and fully reactive to the user's chosen **Settings → Color Palette** (`AppColors.DeepCasino`, `AppColors.DarkSlate`, `AppColors.CardSlate`, and dynamic `AppColors.GoldPrimary` / `GoldAmber`).
- **Typography & Hierarchy**: Bold geometric **Outfit** headings for modal headers, totals, and action labels paired with legible **Plus Jakarta Sans** for player names, validation hints, and numeric grid cells—scaled exclusively in `sp`.
- **Action Deck Layout (Rummy Scoreboard)**:
  - Compact **2×2 button grid** with minimum `48dp` touch targets and Material ripple feedback:
    - Top row: **SHOW** (Emerald `#10B981`, check icon) and **WRONG SHOW** (Crimson `#FF5252`, cancel icon).
    - Bottom row: **FIRST DROP • 20** (Warm Gold/Amber surface with high-contrast label) and **NEXT DROP • 40** (Deep Burnt Orange `#F97316` / `OrangeAccent` surface with high-contrast label).
  - **5 Cards** retains its clean 2-button top row (**SHOW** | **WRONG SHOW**) so its workflow stays uncluttered.
- **Score Grid Badges**:
  - `S` → Emerald green (0 pts, locked)
  - `WS` → Red (Wrong Show penalty, locked)
  - `FD` → Warm Gold/Amber (First Drop penalty, locked, subtle amber border)
  - `ND` → Deep Orange (Next Drop penalty, locked, subtle orange border)
  - Manual numbers → White (0–80 in Rummy, 0–50 in 5 Cards)
- **Interactive Feedback & Motion**: Smooth spring/tween reveal for the pending-drop status pill, elastic icon entrance on dialogs, keyboard-safe insets (`WindowInsets.safeDrawing` + `imePadding()`), and clear snackbar confirmations on drop updates or undos.

---

## 3. Key Product Decisions & Trade-Offs

- **Decision 1: Symbolic Drop Tokens (`"FD"` / `"ND"`) vs. Raw Numbers (`"20"` / `"40"`)**
  - *Chosen Approach*: Store `"FD"` and `"ND"` tokens inside the round score list and resolve their point values dynamically from the match's `firstDropPoints` and `nextDropPoints`.
  - *Why*: Mirrors the existing `"S"` and `"WS"` design, ensures dropped cells stay strictly locked after **Show** unlocks the round, distinguishes a First Drop from a manually typed `20`, and automatically recalculates totals if the scorekeeper edits drop points mid-match.
  - *Alternatives Considered*: Storing raw `"20"` / `"40"` strings was rejected because they would become editable when the round unlocks and wouldn't reflect edited drop point rules.
- **Decision 2: Game-Specific Round Score Cap & Controls**
  - *Chosen Approach*: Gate the **First Drop** / **Next Drop** buttons, **Edit Drop Points** menu option, and **80-point** round cap to **Rummy**, while applying the **15-player** numeric input box to both **Rummy** and **5 Cards**.
  - *Why*: Keeps **5 Cards** faithful to its 50-point rule set and live cloud schema without introducing Rummy-only UI clutter.
- **Decision 3: Smart Round-Aware Undo**
  - *Chosen Approach*: When pending drops exist in the current unshown round, **Undo** clears that in-progress round's drops first; otherwise it clears the most recently completed round.
  - *Why*: Prevents a single mis-tap on First Drop or Next Drop from accidentally erasing the entire previous completed round.

---

## 4. Technical Architecture & Data Strategy *(Technical Reference)*

### Architecture & Component Diagram

```text
┌──────────────────────────────────────────────────────────────────────────┐
│                         Home & Match Entry Flow                          │
│  ┌──────────────────────┐         ┌───────────────────────────────────┐  │
│  │  5 Cards / Rummy Tab │──New───▶│  SetupMatchSheet (Target Points)  │  │
│  │  (Max 15 Players)    │         └─────────────────┬─────────────────┘  │
│  └──────────────────────┘                           │ Opens Match        │
└─────────────────────────────────────────────────────┼────────────────────┘
                                                      ▼
┌──────────────────────────────────────────────────────────────────────────┐
│                           GameScoreScreen                                │
│  ┌────────────────────────────────────────────────────────────────────┐  │
│  │  Action Deck:                                                      │  │
│  │  • Row 1 (All):   [ SHOW ]                [ WRONG SHOW ]           │  │
│  │  • Row 2 (Rummy): [ FIRST DROP • 20 ]     [ NEXT DROP • 40 ]       │  │
│  │  • Banner (Rummy, if drops pending): "Round N • X dropped"         │  │
│  └─────────────────────────────┬──────────────────────────────────────┘  │
│                                │ Selects Active Eligible Player          │
│  ┌─────────────────────────────▼──────────────────────────────────────┐  │
│  │  GameScoreStateHolder (Single Source of Truth)                     │  │
│  │  • processFirstDrop(idx) / processNextDrop(idx) -> writes FD / ND  │  │
│  │  • processShow(idx)      -> writes S, unlocks non-dropped cells    │  │
│  │  • processWrongShow(idx) -> writes WS, keeps FD/ND, 0 for rest     │  │
│  │  • updatePlayerScore()   -> validates 0..80 (Rummy) / 0..50 (5C)   │  │
│  │  • updateDropPoints()    -> updates firstDrop & nextDrop values    │  │
│  │  • undoLastAction()      -> clears pending drops OR last round     │  │
│  │  • addPlayers()          -> supports up to 15 players              │  │
│  └───────────────┬─────────────────────────────────┬──────────────────┘  │
│                  │ Local JSON (Rummy)              │ Supabase RPC (5C)   │
│                  ▼                                 ▼                     │
│  ┌──────────────────────────────┐   ┌─────────────────────────────────┐  │
│  │ MatchRepository (On-Device)  │   │ FiveCardsRemoteRepository       │  │
│  │ Persists GameMatch w/ drop   │   │ Syncs up to 15 players to       │  │
│  │ point defaults (20 / 40)     │   │ Supabase (schema updated to 15) │  │
│  └──────────────────────────────┘   └─────────────────────────────────┘  │
└──────────────────────────────────────────────────────────────────────────┘
```

### Data Model & State

- **`GameMatch` Model**: Add backward-compatible defaults `firstDropPoints: Int = 20` and `nextDropPoints: Int = 40`. Existing saved matches deserialize cleanly with `20` and `40`.
- **`MatchPlayer.totalScore(...)`**: Extended with `firstDropPoints: Int = 20` and `nextDropPoints: Int = 40` so `"FD"` adds `firstDropPoints`, `"ND"` adds `nextDropPoints`, `"S"` adds `0`, `"WS"` adds `wrongShowPoints`, and numeric strings add their integer value.
- **Round Column Tracking**:
  - `activeRoundColumn`: Most recent column containing `"S"` or `"WS"` (for editing manual scores after a Show).
  - `nextRoundColumn`: `lastShowCol + 1` (the live column receiving `"FD"`, `"ND"`, and the upcoming `"S"` or `"WS"`).
  - `pendingDropCount`: Count of players who already have `"FD"` or `"ND"` in `nextRoundColumn`.

### Interactive Component & State Mapping

- **Add Players Dialog (`maxAllowed` up to 15)**:
  - Replaces the fixed number grid with a validated numeric `OutlinedTextField` (`1..maxAllowed`), optional quick-pick chips, and inline error feedback for empty, zero, or out-of-range numbers.
  - Transitioning to Step 2 generates `N` scrollable name fields with IME keyboard padding and validates that all entered player names are non-blank before invoking `addPlayers(names)`.
- **Player Selection Modal (Show / Wrong Show / First Drop / Next Drop)**:
  - Unified action enum (`SHOW`, `WRONG_SHOW`, `FIRST_DROP`, `NEXT_DROP`) drives modal header colors, icon, prompt copy, and point badge.
  - Filters candidates to players who are **not eliminated** (`totalScore < targetScore`) AND **have not already dropped** in `nextRoundColumn`.
  - If all remaining active players have already dropped or no eligible players remain, displays a clear snackbar instead of an empty modal.
- **Score Grid Cells**:
  - Cells holding `"S"`, `"WS"`, `"FD"`, or `"ND"` render as locked styled badges with distinct semantic colors.
  - When a player drops in `nextRoundColumn`, their cell immediately renders `"FD"` or `"ND"`, totals recalculate, and `checkPlayerOutThreshold` triggers `PlayerOutWarningDialog` if the drop reaches or exceeds `targetScore` (with "No (Re-enter)" cleanly clearing the drop).
- **Edit Drop Points Dialog (Rummy Menu)**:
  - Two validated numeric inputs (`First Drop Points`, `Next Drop Points`) allowing non-negative integer updates (`0..100`), persisting immediately and refreshing button badges and all player totals.
