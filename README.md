# Simple Solitaire

Klondike solitaire for an 88-year-old with low vision: jumbo cards, red suits on white cards and black suits on dark cards, cards that move themselves when tapped, and only deals that can be won.

An Android tablet app, landscape only, in Kotlin and Jetpack Compose. The full requirements are in
[docs/solitaire-prd.md](docs/solitaire-prd.md).

## Screenshots

Taken on a 3000 x 2120 Android 15 tablet emulator. They are a reference for how each state should
look, in the order she would meet them.

| | |
|---|---|
| **A new game** <br> ![A new game](docs/screenshots/01-new-game.png) | **Part way through** <br> The face-down pile is used up, so its place reads "Again". <br> ![Part way through](docs/screenshots/02-mid-game.png) |
| **Help me: a card** <br> The suggested card turns yellow with a thicker border. <br> ![Help me suggesting a card](docs/screenshots/03-help-me-card.png) | **Help me: turn a card** <br> The face-down pile gets the same treatment. <br> ![Help me suggesting a turn](docs/screenshots/04-help-me-turn.png) |
| **New game asks first** <br> ![Start a new game?](docs/screenshots/05-new-game-question.png) | **A card that cannot move** <br> The card gives a small sideways nudge and the headline says so. <br> ![That card cannot move yet](docs/screenshots/06-cannot-move.png) |
| **Stuck** <br> Help me has proved the position cannot be won. Undo has a thicker border. <br> ![This one is stuck](docs/screenshots/07-stuck.png) | **A long column** <br> Twelve face-up cards squeezed to fit, with the corner ranks shrunk to stay whole. <br> ![A long column](docs/screenshots/08-long-column.png) |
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
