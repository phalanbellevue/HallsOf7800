# Final Quality Assessment

Final state of The Halls of 7800 compared with the inherited code (`baseline` tag). Same tools and
commands as [BASELINE.md](BASELINE.md). Raw coverage data is in [`quality/final/`](final/).

## Before and after

| Metric | Baseline | Final |
|---|---|---|
| Tests (all passing) | 14 | 284 |
| Test files | 13 | 33 |
| Line coverage, game rules* | 40.3% | 68.1% |
| Branch coverage, game rules* | 25.4% | 54.6% |
| Method coverage, game rules* | 41.8% | 69.0% |
| Line coverage, whole project | 30.5% | 51.8% |
| Mutation score, whole project | 8.5% (442 / 5199) | 24.2% (1269 / 5253) |
| Mutation score, game rules* | n/a | 38.7% (1269 / 3279) |
| Test strength (killed / covered mutants) | 40% | 59% |
| SpotBugs findings | 48 | 0 (20 reviewed and excluded) |
| Architecture rules enforced (ArchUnit) | 0 | 8 + package-cycle check |
| Known beta bugs open | 5 | 0 |

\* without `ui`, `ui.audio` and `app` (JavaFX screens and launchers).

## Coverage by package (line / branch)

| Package | Baseline | Final |
|---|---|---|
| quest | 17.8% / 7.5% | 89.9% / 75.2% |
| combat | 31.3% / 14.2% | 81.8% / 61.3% |
| effect | 62.1% / 38.6% | 100% / 98.2% |
| item | 38.0% / 21.6% | 72.2% / 58.0% |
| entity | 32.1% / 8.3% | 68.1% / 54.0% |
| engine | 30.6% / 16.9% | 65.5% / 53.1% |
| world | 72.3% / 54.3% | 87.0% / 69.6% |
| util | 80.5% / 63.9% | 88.3% / 72.2% |
| progression | 50.0% / 18.6% | 57.0% / 22.9% |
| gen | 51.2% / 40.6% | 52.5% / 43.3% |
| persist | 19.9% / 14.1% | 19.9% / 14.1% |

## Highest-risk classes

| Class | Line coverage before -> after | Note |
|---|---|---|
| `UseItemCommand` | 12% -> 96% | every item effect now tested |
| `MonsterAi` | 0% -> 82% | every state and trait tested |
| `Conversations` | 0% -> 98% | every quest giver in every state |
| `GameSession` | 40% -> 70% | still 849 lines, complexity 158 |
| `CommandCodec` | 38% -> 85% | now rejects bad save tokens |

## What improved

- **Reliability:** all 5 beta bugs fixed, each with a regression test. 1 more defect found and fixed
  (corrupted save tokens misread or crashing with the wrong exception).
- **Save/replay safety:** saves are replays, and 15+ tests now check that runs across seeds,
  difficulties, stuns, potion throws and save/continue rebuild exactly the same game.
- **Test effectiveness:** test strength went from 40% to 59%. Survivor analysis found tests that
  ran code without checking it (for example, nothing would have caught a broken random generator).
- **Static analysis:** SpotBugs went from 48 findings to 0, and any new finding now fails the build.
- **Architecture:** ArchUnit enforces that game rules don't use JavaFX, the clock or unseeded
  randomness, and that no new package cycles appear.
- **CI:** went from "run tests" to tests + coverage gate + SpotBugs gate + architecture tests + PIT
  with a mutation threshold, with reports uploaded on every run.
- **Feature:** Throwable Potions, with tests for all 8 acceptance criteria. Easter egg added with
  tests that show it doesn't change gameplay.

## Remaining weaknesses and risks

- **`GameSession` is still a god class** (849 lines, complexity 158). Issue #14 was left open on
  purpose: a large refactor late in the project was more risk than value. The replay tests now make
  it much safer to do later.
- **73 package cycles** remain (engine, entity, combat, quest and progression depend on each other).
  The cycle check stops new ones from appearing.
- **`persist` (19.9%):** file saving, high scores and lifetime stats have almost no tests. A bug
  there could lose a player's records.
- **`gen` (52%) and `progression` (57%)** are mostly covered indirectly; their output is barely
  checked. Mutation score in `gen` is about 12%.
- **UI (`ui`, `app`) has no automated tests.** Manual play-testing is the only check.
- **Whole-project mutation score is 24%.** Most surviving or uncovered mutants are in the UI, `gen`
  and `progression`.

## Recommendation

The game rules are now well tested, the five reported bugs are fixed, and CI blocks regressions in
coverage, static analysis, architecture and mutation score. The software is ready to release for
gameplay. Before a wider release I'd add tests for `persist` (to protect player records) and then
start breaking up `GameSession`, using the replay tests as a safety net.
