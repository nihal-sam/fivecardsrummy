# Five Cards Cloud Backend Upgrade Plan

Upgrade the **5 Cards** experience to store and sync all match data in **Firebase Firestore**—covering New Game creation, In Progress & Finished lists, live round-by-round scoring, and the 5 Cards Most Wins leaderboard—while keeping **Rummy** strictly local and untouched.

## User Review & Critical Decisions

> [!IMPORTANT]
> **Authentication Constraint & Silent Startup Strategy**: Our Firebase backend provisions Firestore with zero-trust per-user security rules requiring an authenticated Google user (`request.auth.uid`), and does not support anonymous (`signInAnonymously()`) or unauthenticated device-ID-only access. To honor your silent-startup request while meeting backend security requirements, we will run **silent background Google Sign-In (`GetGoogleIdOption`)** during the Splash animation so returning devices connect automatically before reaching Home, paired with a one-tap **Sign in with Google** card inside the **5 Cards** tab as a fallback on brand-new devices. Every 5 Cards match will also store a persistent app-scoped `deviceId`.

- **Confirmed Decision 1 (Scope Isolation)**: Only **5 Cards** pages, match creation, live scoring, match history (`IN PROGRESS` / `FINISHED`), and the 5 Cards leaderboard section will connect to Firebase Firestore. **Rummy** remains 100% local and untouched.
- **Confirmed Decision 2 (Clean Cloud Start)**: Existing local 5 Cards matches will not be migrated; 5 Cards reads and writes cleanly from Cloud Firestore as a fresh cloud-backed room.
- **Recommended Default (5 Cards Leaderboard Sync)**: Because the leaderboard question was skipped, **Top 5 Five Cards Wins** in Settings will automatically compute from your cloud-saved finished 5 Cards matches (while **Top 5 Rummy Wins** stays local).
- **Next Step on Approval**: Approving this plan will prompt the Firebase setup confirmation dialog to provision Firestore, Firebase Auth (Google Sign-In), and security rules for this app.

---

## 1. Overview & Core Concept

- **What It Does**: Replaces local-only storage in the 5 Cards room with real-time **Cloud Firestore** persistence scoped to the signed-in user (`/users/{userId}/five_card_matches/{matchId}`), enriched with a persistent installation `deviceId` and server timestamps (`createdAt`, `updatedAt`).
- **Target Audience / Persona**: Players hosting 5 Cards sessions who want reliable cloud backup of active and completed games, live score persistence across every round action, and cloud-backed win tracking without altering their Rummy workflow.
- **Key Value**: Every 5 Cards action—creating a match, entering round points, recording Show (`S`) or Wrong Show (`WS`), adding/removing players, undoing a round, or finishing a match—persists immediately to the cloud backend with real-time updates and structured error handling.

---

## 2. User Experience & Visual Design

- **Key User Flows**:
  1. **Splash Silent Auth**: While the 3D Ace-of-Hearts / Joker card animation plays on launch, the app silently attempts background sign-in via Credential Manager (`GetGoogleIdOption`) without blocking the splash visuals.
  2. **5 Cards Room (Home Tab 1)**:
     - If silent startup sign-in succeeded (or the user is already signed in), the 5 Cards tab immediately streams `IN PROGRESS` and `FINISHED` cloud matches in real time with loading and empty states.
     - If no authorized Google session exists yet (first install), the 5 Cards tab displays a sleek, dark-slate & gold-accented **"Connect 5 Cards Cloud"** card with a **Sign in with Google** button (`GetSignInWithGoogleOption`), while the **Rummy** tab stays immediately usable offline.
  3. **Create Match (`NEW GAME`)**: Submitting the target score creates a new Firestore match document (`isFinished: false`, `deviceId`, `userId`, `createdAt`, `updatedAt`) and opens the live 5 Cards Scoreboard.
  4. **Live Scoreboard & Match Lifecycle**: All score edits, Shows, Wrong Shows, player additions/removals, Wrong Show point changes, Undo Last Show, and Match Finish actions sync to Firestore with fail-safe error feedback (snackbars / error states) and never crash on offline or permission errors.
  5. **Most Wins Leaderboard**: Reads live finished 5 Cards matches from Firestore when signed in to populate **Top 5 Five Cards Wins**, while **Top 5 Rummy Wins** continues reading local storage.
- **Visual Identity & Theme**:
  - Preserves the existing dark casino aesthetic: Deep Casino (`#0B1319`), Dark Slate (`#0F172A`), Card Slate (`#1E293B`), Gold Primary (`#FFD700`), Emerald Show (`#10B981`), and Red Alert (`#FF5252`), with `Outfit` display headers and `Plus Jakarta Sans` body typography.
  - Adds subtle cloud-sync status indicators, loading spinners, retryable error banners, and a styled Google Sign-In prompt card matching the existing gold-bordered dark card style.
- **Interactive Feedback & Motion**:
  - Loading indicator while Firestore initializes or streams initial matches.
  - Non-blocking snackbar feedback if a cloud write encounters a network or validation issue, preserving user-entered edits safely.
  - Smooth transitions between the Sign-In prompt and live 5 Cards room keyed by the authenticated user ID (`key(uid)`).

---

## 3. Key Product Decisions & Trade-Offs

- **Decision 1: Silent Background Auth on Splash + Interactive Fallback in 5 Cards Tab**
  - *Chosen Approach*: Run `GetGoogleIdOption` silently during `SplashScreen`; render a `Sign in with Google` card only inside the 5 Cards tab if unauthenticated, rather than blocking the entire app.
  - *Why*: Matches the user's silent-startup experience on returning devices while leaving **Rummy** completely untouched and accessible even before signing in, and strictly satisfies zero-trust Firestore rules (`request.auth != null`).
  - *Alternatives Considered*: Anonymous Auth (`signInAnonymously()`) or unauthenticated device-ID rules—rejected because anonymous auth is unprovisioned on this backend and open rules expose user data.
- **Decision 2: Separate Cloud Repository for 5 Cards vs. Shared Local Repository for Rummy**
  - *Chosen Approach*: Introduce a dedicated `FiveCardsFirestoreRepository` backed by the provisioned named Firestore database (`R.string.firestore_database_id`) and keep the existing local `MatchRepository` exclusively for Rummy and audio preferences.
  - *Why*: Guarantees zero regressions in Rummy while giving 5 Cards clean real-time snapshot listeners, server timestamps, and `Result<T>` mutation safety.
  - *Alternatives Considered*: Routing both games through Firestore—rejected per user instruction to upgrade 5 Cards only.
- **Decision 3: User-Scoped Subcollection Schema (`/users/{userId}/five_card_matches/{matchId}`)**
  - *Chosen Approach*: Nest 5 Cards match documents under each user's UID with `deviceId`, `targetScore`, `wrongShowPoints`, `players` (bounded list of player maps), `finished`, `winnerName`, `createdAt`, and `updatedAt`.
  - *Why*: Enforces strict per-user isolation at the path level, prevents cross-user scraping, avoids `is`-prefixed boolean serialization mismatches (`finished` instead of `isFinished` in Firestore fields or explicit `@PropertyName`), and guarantees `allow list` queries align 1:1 with Firestore rules.

---

## 4. Technical Architecture & Data Strategy *(Technical Reference)*

- **Architecture & Component Diagram**:

```text
┌───────────────────────────────────────────────────────────────────────────┐
│                         App Entry & SplashScreen                          │
│  • Plays 3D card animation + intro audio                                  │
│  • Runs silent CredentialManager auto-sign-in (GetGoogleIdOption)         │
└────────────────────────────────────┬──────────────────────────────────────┘
                                     ▼
┌───────────────────────────────────────────────────────────────────────────┐
│                          HomeScreen (2 Tabs)                              │
├────────────────────────────────────┬──────────────────────────────────────┤
│         TAB 1: 5 CARDS             │            TAB 2: RUMMY              │
│  [Auth Gate: key(uid)]             │  (Untouched Local Mode)              │
│   ├─ If signed out:                │   └─ Local MatchRepository           │
│   │   └─ 5 Cards Cloud Sign-In Card│      (SharedPreferences JSON)        │
│   │      (GetSignInWithGoogleOption│                                      │
│   └─ If signed in:                 │                                      │
│       └─ FiveCardsRoomViewModel    │                                      │
│           ├─ New Game -> Firestore │                                      │
│           ├─ In Progress (Live)    │                                      │
│           └─ Finished (Live)       │                                      │
└──────────────────┬─────────────────┴──────────────────┬───────────────────┘
                   │                                    │
                   ▼                                    ▼
┌────────────────────────────────────┐   ┌──────────────────────────────────┐
│   FiveCardsFirestoreRepository     │   │    Local MatchRepository         │
│ • Named DB: firestore_database_id  │   │  • Rummy matches (local prefs)   │
│ • Path: users/{uid}/               │   │  • Winner audio setting          │
│         five_card_matches/{matchId}│   └──────────────────────────────────┘
│ • Real-time .snapshots() Flow      │
│ • ServerTimestampBehavior.ESTIMATE │
│ • Result<T> mutations + JSON error │
│   logging (handleFirestoreError)   │
└──────────────────┬─────────────────┘
                   ▼
┌────────────────────────────────────┐
│     Cloud Firestore & Auth         │
│ • Hardened firestore.rules         │
│ • Verified via firestore.test.js   │
│   on local Firestore emulator      │
└────────────────────────────────────┘
```

- **Data Model & State**:
  - **Cloud Match Document** (`users/{userId}/five_card_matches/{matchId}`):
    - `@DocumentId val id: String` (never stored inside document fields)
    - `userId: String` (must match `request.auth.uid`)
    - `deviceId: String` (persistent app-installed UUID stored locally in preferences)
    - `gameName: String` (`"5 CARDS"`)
    - `targetScore: Long` (`1..100000`)
    - `wrongShowPoints: Long` (`0..1000`)
    - `players: List<CloudMatchPlayer>` (bounded up to 10 players; each holds `name: String` and `scores: List<String>`)
    - `finished: Boolean` (avoids `is`-prefix mapping pitfalls while mapping seamlessly to UI `isFinished`)
    - `winnerName: String?` (omitted when null via `.filterValues { it != null }`)
    - `dateMillis: Long` (display sort timestamp)
    - `@ServerTimestamp createdAt: Timestamp?` & `updatedAt: Timestamp?`
- **Interactive Component & State Mapping**:
  - **Splash Silent Auth**: Runs once on launch; updates Firebase Auth state automatically if an authorized Google credential is present; never blocks navigation to Home if no credential is stored yet.
  - **5 Cards Auth Card**: Interactive `GoogleSignInButton` (`GetSignInWithGoogleOption`) catches `GetCredentialCancellationException` cleanly, resets loading state, and unlocks `FiveCardsRoomViewModel(key = uid)` upon success.
  - **5 Cards Lobby & Scoreboard**:
    - `observeFiveCardMatches(uid)` maps Firestore snapshots (using `ServerTimestampBehavior.ESTIMATE`) into `UiState<List<GameMatch>>` with two-tier `CancellationException` unwrapping.
    - `createMatch`, `saveMatchProgress`, `finishMatch`, and `deleteMatch` wrap writes in `try/catch` returning `Result<Unit>`, preserving immutable `userId` and `createdAt` while writing `FieldValue.serverTimestamp()` to `updatedAt`.
    - `GameScoreScreen` routes `"5 CARDS"` matches through `FiveCardsFirestoreRepository` and `"RUMMY"` matches through the local `MatchRepository`.
  - **Settings -> Most Wins**: Queries cloud-finished 5 Cards matches (when signed in) for **Top 5 Five Cards Wins**, and local Rummy matches for **Top 5 Rummy Wins**.
- **Security & Testing Strategy**:
  - Define `/firebase-blueprint.json` and hardened `/firestore.rules` enforcing `request.auth != null`, `request.auth.uid == userId`, `isValidId(matchId)`, strict schema/size bounds (`isValidFiveCardMatch`), immutable `userId` and `createdAt`, and server timestamp bounds (`<= request.time`).
  - Configure single-database `firebase.json` targeting `firestore_database_id` on port `8085`, verify all rules and client queries with `firestore.test.js` (`@firebase/rules-unit-testing`), compile cleanly, and deploy rules via `DeployRules`.
