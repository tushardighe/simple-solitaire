# Simple Solitaire: Product Requirements

Version 1.0, 30 November 2026

A standalone app: it shares no code, data, settings or files with any other app, and this document contains everything needed to build it.

## 1. Purpose

Klondike solitaire for an 88-year-old with low vision. Jumbo cards, red suits on white cards and black suits on dark cards, cards that move themselves when tapped, and only deals that can be won.

## 2. Design rules

These apply to every screen and override any other consideration.

1. **Nothing is communicated by colour alone.** Every state is also carried by a shape, a frame, a line or words. The player has low vision and difficulty telling some colours apart, green and purple in particular.
2. **Dark on light, high contrast.** Everything that matters is drawn in `#3D1029` on white, pale pink or yellow, at a contrast of at least 7:1.
3. **Large.** No control on her screen is smaller than 100 mockup pixels in either dimension.
4. **Tap only.** No dragging, swiping, long presses or double taps on her screen.
5. **Nothing is ever lost by accident.** The game saves itself after every move. Starting a new game asks first.
6. **No pressure.** No timer, no ranking, no streaks, no statistics.
7. **No choices on her screen.** Every option lives in the settings sheet. Her screen has only the controls needed to play.

## 3. Target device and platform

- OnePlus 12.1 inch tablet, Android 15 (confirm with `adb shell getprop ro.product.model` and `adb shell getprop ro.build.version.release`).
- Tablet only. Landscape only: lock the activity to landscape (`sensorLandscape`). Seven columns of cards are too small in portrait.
- Kotlin, Jetpack Compose, single activity. `minSdk 30`.
- `INTERNET` permission, used only to read the settings sheet.
- Sideloaded APK, installed and launched like any other app. Its own project, package name and repository. No shared modules or libraries with other apps beyond public open-source dependencies.

## 4. Reference mockup

Canvas page: https://claude.ai/artifact/1gV2MMd1LN9kVrYua8mxe2#page-solitaire

Use the Landscape artboard (1260 x 890). The Portrait artboard on that page is superseded and must be ignored. Pixel values in this document are mockup pixels. Convert with:

```
scale = min(screenWidthDp, screenHeightDp) / 890
dp = mockupPx * scale
```

The mockup omits the New game confirmation card and all animation; both are specified here.

## 5. The game screen

### Shared elements

- **Headline:** shows the game's name (accent colour, weight 900) until there is something to say, then a short message (27 to 28 px, `#3D1029`, up to two lines). A message stays until her next accepted tap.
- **Flower:** 76 px, beside the headline. Decorative on a short tap. A 2 second hold opens Setup (section 7).
- **White buttons** (Undo, Help me): white, 4 px `#3D1029` border, radius 28, 30 px label, weight 900.
- **Accent button** (New game): accent fill, white 30 px label, radius 28.
- **Pressed state:** scale to 97 percent. Soft click sound on every accepted tap if sounds are on.
- **Debounce:** ignore a second tap on the same control within 300 ms.

### 5.1 Layout

Padding 40. Seven equal columns with 14 px gaps (each about 156 wide). Row gap 18.

| Row | Height | Content |
|---|---|---|
| 1 | 84 | Columns 1 to 4: headline and flower. Columns 5 to 7: Undo, Help me, New game (equal, gap 12) |
| 2 | 206 | Column 1: face-down pile. Column 2: turned-up pile. Column 3: empty. Columns 4 to 7: the four home piles |
| 3 | fills (about 484) | The seven columns of the layout |

### 5.2 Cards

- Size: one column wide, 206 high. 4 px `#3D1029` border, radius 16. White or dark, by suit (below).
- Top-left: the rank (A, 2 to 10, J, Q, K) at 50 px, weight 900, with the suit shape (40 px) beside it. This strip is what stays visible when cards overlap.
- Bottom centre: the suit shape again at 84 px.
- **The two colours of suit are told apart by the whole card, light or dark, so that it reads by brightness alone.** Hearts and diamonds are white cards with the rank and suit shape in solid red, `#D0021B`. Spades and clubs are dark cards: filled `#3D1029`, with the rank and suit shape in solid white and a 2 px white line inset 6 px, which keeps neighbouring dark cards apart (it moves towards the edge in a squeezed column, to stay clear of the shrunk rank). A column of alternating colours is a column of light and dark stripes. Two earlier versions were dropped: hearts and diamonds as hollow dark outlines made the alternating rule too hard to follow in play, and red against dark marks on white cards for all four suits could not be told apart by the player.
- Suit shapes, as SVG paths on a 24 unit square:
  - Spade: `M12 2C7 8 3 11 3 15a4.5 4.5 0 0 0 8 2.8V22h2v-4.2A4.5 4.5 0 0 0 21 15c0-4-4-7-9-13z`
  - Heart: `M12 21C5 15 2 11.5 2 8a5 5 0 0 1 10-1.5A5 5 0 0 1 22 8c0 3.5-3 7-10 13z`
  - Club: `M12 2a4.6 4.6 0 0 0-3.4 7.7A4.6 4.6 0 1 0 11 16.6V22h2v-5.4a4.6 4.6 0 1 0 2.4-6.9A4.6 4.6 0 0 0 12 2z`
  - Diamond: `M12 2l8 10-8 10-8-10z`
- Face-down card: `#A8245F` with a 4 px `#3D1029` border and a pale `#F9BFD3` inner frame (4 px wide, inset 8 px).
- Empty place: 4 px dashed `#C99BB0` outline, radius 16.
- In a column, each face-down card shows 24 px and each face-up card shows 66 px before the next card covers it. When a column would run off the screen, reduce the face-up step for that column so it fits, never below 44 px.

### 5.3 Rules

Standard Klondike:

- Seven columns of 1 to 7 cards, the last card of each face up. The remaining 24 cards form the face-down pile.
- In the columns, cards build downward in alternating colour: a red (light) card on a black (dark) card or a black card on a red card, one rank lower. Only a King may go on an empty column.
- Home piles build upward from Ace to King in one suit.
- The face-down pile turns **one card at a time**. When it is empty, tapping its place turns the turned-up pile back over. There is no limit on the number of times through.
- When a face-down card in a column is uncovered, it turns face up by itself.
- Cards never move back from a home pile.

### 5.4 Playing: one tap moves a card

She never drags and never chooses a destination. Tapping a face-up card moves it, with any cards lying on top of it, to the first of these that is legal:

1. Its home pile (single cards only).
2. A column whose last card it can sit on, taking the leftmost if there are several.
3. An empty column, for a King, unless the King is already the first card of its column.

- The move is animated over 250 ms so she can see where the card went.
- If none is legal: the card gives a small sideways nudge (no colour change) and the headline reads "That card cannot move yet."
- Tapping the face-down pile turns one card. When the pile is empty its place shows the word "Again"; tapping it starts through the cards again.
- Tapping a face-down card in a column, a home pile or an empty place does nothing.

### 5.5 Winnable deals only

Every deal must be winnable.

- Bundle a list of at least 500 deals, each verified winnable under these exact rules (one card at a time, unlimited times through). The list is produced at build time by a solver included in the project's test tools; the solver and the list generation must be reproducible from the repository.
- New game picks a deal at random from the list, not repeating any of the last 50 played.
- A unit test replays each bundled deal's recorded solution through the game engine and confirms it finishes.

A winnable deal can still be played into a corner. Section 5.6 and 5.7 handle that.

### 5.6 Help me

One tap suggests the next move without making it:

- The suggested card turns `#FFD166` with an 8 px `#3D1029` border, and the headline reads "Try this card." A dark card turns yellow too, its rank and suit shape in `#3D1029` while it is suggested.
- Or the face-down pile gets the same treatment with "Turn over a new card."

How the suggestion is chosen:

1. Each bundled deal stores its solution. While her moves so far match that solution, Help me suggests its next move, so following Help me from the first move always wins.
2. Once she has left that path, Help me runs the solver on the current position with a 1 second limit and suggests the first move of the solution it finds.
3. If the solver proves the position can no longer be won, the headline reads "This one is stuck. Tap Undo, or New game." and the Undo button gains a 7 px border until her next tap.
4. If the solver runs out of time, fall back to: a card that can go home; otherwise a move that uncovers a face-down card; otherwise turn a card.

### 5.7 Undo

Reverses her last move or turn of a card. Unlimited steps back to the start of the deal.

### 5.8 Finishing

- When every card is face up and the face-down and turned-up piles are both empty, the remaining cards go home by themselves, one every 120 ms. This can be turned off with `auto_finish`.
- When all 52 cards are home, show a centred card: a large flower (140), "Well done!" (60 px, accent), "Every card is home." (30 px) and one **New game** button. A short, gentle chime plays if sounds are on. No time, move count or score.

### 5.9 New game

- Tapping New game shows a centred card over a dimmed screen: "Start a new game?" (50 px), "This game will be cleared." (30 px), and two 110 px high buttons: **Keep playing** (white, dark border, on the left) and **New game** (accent fill, on the right).
- Tapping outside the card or pressing system Back is the same as Keep playing.
- If the current game is already finished, New game starts at once without asking.

### 5.10 Other behaviour

- Opening the app always resumes the game in progress. There is no title screen or menu.
- System Back on the game screen does nothing. Home leaves the app.
- The screen stays on while the game is in the foreground.
- Status bar hidden (immersive mode).

## 6. Engine requirements

- The rules engine is pure Kotlin with no Android dependencies, so the solver, the deal list generator and the unit tests all run on a development machine.
- Unit tests cover every legal and illegal move in 5.3, the destination order in 5.4, turning back through the pile, and Undo across each kind of move.

## 7. Setup screen

Reached by pressing and holding the flower for 2 seconds. A thin ring fills around the flower from the 0.5 second mark; releasing early cancels. No password. It is the only screen besides the game.

Contents:

1. **Settings sheet link:** a text field and a Save button.
2. **Refresh now:** fetches the sheet immediately.
3. **Status:** time of the last successful fetch, or the last error in plain words.
4. **Current settings:** a read-only list of every setting in section 8 with the value now in use and whether it came from the sheet or is the default.
5. **Back to the game.**

There are no editable settings on this screen other than the link.

## 8. Remote settings from a Google Sheet

The admin changes options by editing a Google Sheet shared as "anyone with the link can view". The app has its own sheet link, its own fetching and parsing code, and its own cache. It does not read any other app's link or settings.

The app reads only a tab named `Solitaire`. The admin may keep that tab in a spreadsheet of its own or alongside tabs used for other purposes.

### 8.1 Sheet format

Two columns, a header row, then one setting per row:

| setting | value |
|---|---|
| auto_finish | yes |
| help_button | yes |
| colour | rose |
| sounds | yes |

### 8.2 Settings

| Setting | Allowed values | Default | Takes effect |
|---|---|---|---|
| auto_finish | `yes`, `no` | `yes` | Immediately |
| help_button | `yes`, `no` | `yes` | Immediately |
| colour | `rose`, `plum`, `lavender` | `rose` | Immediately |
| sounds | `yes`, `no` | `yes` | Immediately |

`colour` sets the accent (headline, New game button): rose `#A8245F`, plum `#6E2A7F`, lavender `#5B4A9E`.

A setting marked "next new game" never interrupts a game in progress.

### 8.3 Fetching

- Read the tab as CSV over HTTPS: `https://docs.google.com/spreadsheets/d/<sheet id>/gviz/tq?tqx=out:csv&sheet=Solitaire`. Extract the sheet id from whatever link form the admin pastes.
- Fetch when the app comes to the foreground if the last successful fetch is more than 15 minutes old, and on Refresh now.
- Timeout 10 seconds. Fetching never blocks or delays the game.
- Cache the last good settings in the app's private storage. Offline, or on any error, keep using the cache; with no cache, use the defaults.
- Parsing is forgiving: names and values are trimmed and case-insensitive; `yes/no`, `true/false`, `on/off` and `1/0` are all accepted; unknown rows are ignored; an invalid value falls back to that setting's default and is reported on the Setup screen.
- She never sees an error, a loading indicator or any sign that a fetch happened.
- Only settings are read. The app sends nothing about her play anywhere.

## 9. Visual design

| Token | Value |
|---|---|
| Ground | `#FFF0F5` |
| Ink | `#3D1029` |
| Secondary text | `#5C2A44` |
| Accent, default (rose) | `#A8245F` |
| Soft line | `#C99BB0` |
| Pale pink | `#F8DCE7` |
| Selected or suggested | `#FFD166` |
| Soft border and shadow | `#F3A9C4` |
| Dimmed overlay | `#3D1029` at 60 percent |

- **Typeface:** Nunito 700 and 900, bundled (SIL Open Font License).
- **Flower:** drawn in code, no image assets. On a 24 unit square: five round petals of radius 4 in `#EE7FA8`, centred at (12, 6.5), (17.2, 10.3), (15.2, 16.4), (8.8, 16.4) and (6.8, 10.3), and a centre of radius 2.6 at (12, 12) in `#FFD166`.
- **Cards over the screen:** white, radius 40, padding 48, 640 wide, centred.

## 10. Language

- All text from string resources, English and Hindi, chosen by the device language.
- Numbers are always Western numerals.
- Strings to translate: Solitaire, Undo, Help me, Again, That card cannot move yet., Try this card., Turn over a new card., This one is stuck. Tap Undo, or New game., Well done!, Every card is home., Start a new game?, This game will be cleared., Keep playing, New game, and the Setup screen text.

## 11. Saved state

Stored in the app's private storage and written after every move: the deal, every pile, which cards are face up, and the undo history. Also the sheet link and the cached settings. A corrupt save falls back to a fresh game without a crash or a message.

## 12. Out of scope

Portrait layout, dragging cards, draw-three, scoring, timers, move counters, other solitaire games, card back choices. Also: adverts, accounts, sharing, achievements, daily challenges, themes, phone layout, and any in-app settings other than the sheet link.

## 13. Acceptance tests on the tablet

1. The app stays in landscape however the tablet is held.
2. Tapping a card that can go home sends it home. Tapping a card in the middle of a face-up run moves it and the cards on it together.
3. Tapping a card with no legal move shows the nudge and the message, and nothing else changes.
4. Hearts and diamonds are white cards with red marks and spades and clubs are dark cards with white marks, at both sizes of suit shape, and each card's rank is the colour of its suit shape. A dark face-up card is never mistaken for a face-down card.
5. Starting 20 new games and following Help me on every move from the first wins all 20.
6. In a test position known to be unwinnable, Help me shows the "stuck" message and highlights Undo.
7. Undo steps back through moves, turned cards and turning the pile over.
8. With every card face up and the piles empty, the remaining cards go home by themselves and "Well done!" appears.
9. A column of 13 face-up cards fits on screen.
10. Reopening the app after a reboot shows the same game exactly as she left it.
11. New game during a game asks first, and Keep playing returns with nothing changed. New game after finishing starts at once.
12. Viewed in greyscale (Developer options, Simulate colour space, Monochromacy), every state is still distinguishable.
13. With Wi-Fi off, the app starts and plays normally using the last settings, with no visible error.
14. An invalid value in the sheet falls back to the default and is reported on the Setup screen.
15. Holding the flower for 2 seconds opens Setup, and a short tap does nothing.
16. Switching the device language to Hindi changes all text.

## 14. Suggested build order

1. Rules engine with unit tests.
2. Solver and the bundled list of winnable deals.
3. Game screen with tap-to-move, animation, Undo and saved state.
4. Help me, the stuck state, automatic finish.
5. Setup screen and sheet settings.
6. Hindi strings, sounds, and the full acceptance pass.
