# Five Card Rummy

Native Android (Kotlin + Jetpack Compose) scorekeeper and match tracker for **5 Cards** and **Rummy** card games.

## Features

- **Animated Splash & Audio**: 3D flipping Ace of Hearts / Joker card animation with intro theme audio.
- **5 Cards & Rummy Rooms**: Dedicated tabs with fanned animated card hands, match setup (target/elimination score), and persistent in-progress & finished match history.
- **Live Match Scoreboard**:
  - Support for up to 10 players (5 Cards) and 5 players (Rummy), including mid-game player addition with automatic average-point calculation.
  - Round-by-round score grid (expanding in multiples of 5), **Show** (`S`), **Wrong Show** (`WS`), customizable wrong-show penalty points, **Undo Last Show**, and elimination threshold warnings.
  - Animated **Scoreboard** modal with live score counting and rank reordering, plus built-in **Text-to-Speech** scoreboard readout.
  - Automatic winner detection, 360-degree confetti celebration, and customizable victory audio tracks.
- **Settings & Leaderboard**: Selectable victory audio previews and Top 5 Most Wins leaderboards for both Rummy and 5 Cards.
