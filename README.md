# Simple Solitaire

Klondike solitaire for an 88-year-old with low vision: jumbo cards, red suits on white cards and black suits on dark cards, cards that move themselves when tapped, and only deals that can be won.

An Android tablet app, landscape only, in Kotlin and Jetpack Compose. The full requirements are in
[docs/solitaire-prd.md](docs/solitaire-prd.md).

## Card colours

The two colours of suit are told apart by the whole card, not by the colour of the ink:

| Suits | Card | Rank and suit shape |
|---|---|---|
| Hearts, diamonds | White | Red, `#D0021B` |
| Spades, clubs | Dark, `#3D1029` | White, with a thin white line just inside the edge |

An earlier version drew all four suits on white cards, red or dark. Both inks are dark on white, so
they differed almost only in hue, and the player could not tell them apart. A light card against a
dark card reads by brightness alone, with no colour vision needed, and the rule for the columns
becomes "dark on light, light on dark": a run of cards shows as stripes.

- The face-down card stays rose with a pale inner frame and no rank, so it is not mistaken for a
  dark card.
- The card Help me suggests turns yellow whatever its suit. A spade or club has its rank and shape
  in dark ink while it is yellow.
- In a squeezed column the white edge line moves towards the edge, to stay clear of the shrunk rank.

## Screenshots

Taken on a 3000 x 2120 Android 15 tablet emulator. They are a reference for how each state should
look, in the order she would meet them.

| | |
|---|---|
| **A new game** <br> ![A new game](docs/screenshots/01-new-game.png) | **Part way through** <br> The face-down pile is used up, so its place reads "Again". <br> ![Part way through](docs/screenshots/02-mid-game.png) |
| **Help me: a card** <br> The suggested card turns yellow with a thicker border. Here it is a club, so its marks are dark for the moment. <br> ![Help me suggesting a card](docs/screenshots/03-help-me-card.png) | **Help me: turn a card** <br> The face-down pile gets the same treatment. <br> ![Help me suggesting a turn](docs/screenshots/04-help-me-turn.png) |
| **New game asks first** <br> ![Start a new game?](docs/screenshots/05-new-game-question.png) | **A card that cannot move** <br> The card gives a small sideways nudge and the headline says so. <br> ![That card cannot move yet](docs/screenshots/06-cannot-move.png) |
| **Stuck** <br> Help me has proved the position cannot be won. Undo has a thicker border. <br> ![This one is stuck](docs/screenshots/07-stuck.png) | **A long column** <br> Twelve face-up cards squeezed to fit, with the corner ranks shrunk to stay whole. The light and dark stripes still show the alternating run. <br> ![A long column](docs/screenshots/08-long-column.png) |
| **Finished** <br> ![Well done!](docs/screenshots/09-well-done.png) | **Hindi** <br> ![The game in Hindi](docs/screenshots/11-hindi.png) |
| **Setup** <br> Opened by holding the flower for 2 seconds. <br> ![Setup](docs/screenshots/10-setup.png) | **Setup in Hindi** <br> ![Setup in Hindi](docs/screenshots/12-setup-hindi.png) |

## Building and installing

```
gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

`gradlew test` runs the unit tests of both modules.

## Layout of the project

- `engine`: the rules, the solver and the bundled deals. Pure Kotlin, so it runs on a development
  machine.
- `app`: the Android app. Screens, the settings sheet, the saved game and sounds.

The 600 bundled deals are in `engine/src/main/resources/app/simplesolitaire/engine/deals.txt`, each
with the taps that win it. `gradlew :engine:generateDeals` writes the same file again from the
solver.

## The settings sheet

Options are set in a Google Sheet shared as "Anyone with the link can view", in a tab named
`Solitaire`. Paste the sheet's link into the Setup screen.

| setting | value |
|---|---|
| auto_finish | yes |
| help_button | yes |
| colour | rose |
| sounds | yes |

| Setting | Allowed values | Default | What it does |
|---|---|---|---|
| `auto_finish` | `yes`, `no` | `yes` | Once every card is face up and both piles are empty, the rest go home by themselves. |
| `help_button` | `yes`, `no` | `yes` | Shows or hides the Help me button. |
| `colour` | `rose`, `plum`, `lavender` | `rose` | Accent colour of the headline and the New game button. |
| `sounds` | `yes`, `no` | `yes` | The tap click and the finishing chime. |
