# Initial Quality Baseline

Snapshot of The Halls of 7800 as inherited, before any changes. Measured on 2026-12-07 from the
`baseline` tag (starter commit `5e7f971`) using JDK 17+, Maven Wrapper, and the tools already
declared in `pom.xml`. Raw reports are saved in [`quality/baseline/`](baseline/).

Commands used:

```bash
./mvnw clean test                                  # JUnit 5 + JaCoCo
./mvnw org.pitest:pitest-maven:mutationCoverage    # PIT (default mutators)
./mvnw compile spotbugs:spotbugs                   # SpotBugs (default threshold)
```

## Summary

| Metric | Whole project | Game rules only* |
|---|---|---|
| Source files / test files | 125 / 13 | — |
| Tests (all passing) | 14 | — |
| Line coverage (JaCoCo) | 30.5% (1846 / 6056) | 40.3% (1846 / 4583) |
| Branch coverage (JaCoCo) | 20.6% | 25.4% (665 / 2615) |
| Method coverage (JaCoCo) | 36.6% | 41.8% |
| Mutation score (PIT) | 8.5% (442 / 5199 killed) | — |
| Mutants with no coverage | 4084 (78.6%) | — |
| Test strength (killed / covered mutants) | 40% | — |
| SpotBugs findings | 48 (all priority 2) | — |

\* "Game rules only" excludes the `ui`, `ui.audio` and `app` packages (JavaFX screens, synthesized
audio and launchers), which have no tests and are not practical to unit test. The README states
the rules have no JavaFX dependency, so the rules packages are the main target for testing.

## Coverage by package (JaCoCo)

| Package | Lines | Line cov. | Branch cov. |
|---|---|---|---|
| `ui.audio` | 265 | 0.0% | 0.0% |
| `ui` | 1027 | 0.0% | 0.0% |
| `app` | 181 | 0.0% | 0.0% |
| `quest` | 286 | 17.8% | 7.5% |
| `persist` | 236 | 19.9% | 14.1% |
| `engine` | 1240 | 30.6% | 16.9% |
| `combat` | 99 | 31.3% | 14.2% |
| `item` | 492 | 38.0% | 21.6% |
| `entity` | 744 | 32.1% | 8.3% |
| `progression` | 128 | 50.0% | 18.6% |
| `gen` | 604 | 51.2% | 40.6% |
| `effect` | 132 | 62.1% | 38.6% |
| `world` | 545 | 72.3% | 54.3% |
| `util` | 77 | 80.5% | 63.9% |

### Most complex classes (cyclomatic complexity, JaCoCo)

| Class | Complexity | Line cov. | Note |
|---|---|---|---|
| `engine.GameSession` | 157 | 39.9% | 841 lines; central entry point for every action |
| `ui.GameView` | 138 | 0.0% | UI |
| `entity.MonsterAi` | 90 | 0.0% | all monster behavior untested |
| `gen.RoomDecorator` | 90 | 71.1% | |
| `world.Floor` | 87 | 59.1% | |
| `entity.Player` | 83 | 37.9% | |
| `ui.TitleScreen` | 81 | 0.0% | UI |
| `engine.UseItemCommand` | 71 | 12.0% | every potion/scroll/food/wand effect |
| `ui.TileRenderer` | 67 | 0.0% | UI |
| `world.Room` | 61 | 86.1% | |

## Mutation testing (PIT)

5199 mutants generated: 434 killed, 8 timed out (counted as killed), 673 survived, 4084 not
covered by any test. The low score is driven mainly by missing coverage (79% of mutants are never
reached). Even where code is covered, only 40% of mutants are killed, so several existing tests
execute code without checking its results well.

| Mutator | Generated | Killed | Survived | No coverage |
|---|---|---|---|---|
| NegateConditionals | 1329 | 195 (+6 timed out) | 219 | 909 |
| Math | 1519 | 50 (+2 timed out) | 106 | 1361 |
| ConditionalsBoundary | 363 | 28 | 107 | 228 |
| VoidMethodCall | 990 | 20 | 104 | 866 |
| PrimitiveReturns | 229 | 33 | 41 | 155 |
| EmptyObjectReturnVals | 244 | 14 | 33 | 197 |
| BooleanTrueReturnVals | 126 | 17 | 23 | 86 |
| NullReturnVals | 293 | 68 | 21 | 204 |
| BooleanFalseReturnVals | 77 | 7 | 13 | 57 |
| Increments | 22 | 0 | 4 | 18 |
| InvertNegs | 7 | 2 | 2 | 3 |

The 107 surviving boundary mutants mean off-by-one errors in comparisons (`<` vs `<=`) would
largely go undetected.

## Static analysis (SpotBugs)

48 findings, all priority 2 (medium), none high priority.

| Bug type | Count | Assessment |
|---|---|---|
| `CT_CONSTRUCTOR_THROW` | 24 | Constructors that validate and throw (for example `Inventory`, `Item`, `Floor`). Low real risk because the classes are not used in a security context; can be resolved by making classes `final` where appropriate. |
| `EI_EXPOSE_REP` / `EI_EXPOSE_REP2` | 18 | Getters/constructors that share mutable internal objects. Worth reviewing in `persist` and `engine`, where outside code could change saved state. |
| `MS_PKGPROTECT` | 3 | Mutable static fields that should be package-private or immutable. |
| `DCN_NULLPOINTER_EXCEPTION` | 1 | `CommandCodec.parse` catches `NullPointerException` to detect malformed tokens instead of validating input. |
| `ICAST_IDIV_CAST_TO_DOUBLE` | 1 | `SymbolLegend` integer division result cast to double (layout only). |
| `IM_BAD_CHECK_FOR_ODD` | 1 | `RoomDecorator.paintPillars` uses `x % 2 == 1`; the values are never negative here, so this is a false positive. |

## Continuous integration

`.github/workflows/quality.yml` runs `./mvnw -B clean test` on push and pull request. It does
not publish the JaCoCo report, run PIT or SpotBugs, keep any reports as artifacts, or enforce any
coverage or static-analysis threshold. A drop in quality would not be noticed by CI.

## Reported defects (BUGS.md): initial investigation

All five beta reports were traced to a likely root cause by reading the code. None is covered by
an existing test.

| # | Report | Likely root cause | Impact |
|---|---|---|---|
| 1 | Shield doesn't stop poison | `CombatResolver.resolve` applies on-hit effects when `damage > 0`, using damage *before* the shield instead of the damage that got through | Gameplay rule broken; potion of shielding and tiger blessing under-deliver |
| 2 | Lost gold buying with full pack | `Shop.buy` spends gold and removes stock before checking that the pack can hold the item | Permanent loss of player resources |
| 3 | Archivist counts one page | `QuestLog.countQuestItems` counts stacks, not item quantities; three pages stack into one slot | Quest cannot be completed |
| 4 | Continue restores a different state | `GameSession.submit` does not record the player's command when the player is stunned, but a turn still passes; on replay every later command is shifted by one | Breaks save/continue and replays (the game's core determinism guarantee); highest risk |
| 5 | Fell past a guardian | `Traps` trapdoor case does not check `session.livingBoss()`, unlike `StairsCommand` | Bypasses intended progression |

## Main risks and weaknesses

1. **Determinism and save/replay are fragile and barely tested.** Saves are action logs that are
   replayed, so any recording mismatch silently corrupts a run (bug 4). Only one replay test
   exists.
2. **Core rules logic is largely untested.** `UseItemCommand` (12%), `MonsterAi` (0%), `quest`
   (7.5% branch) and `entity` (8.3% branch) hold most game rules but have almost no tests.
3. **Weak test oracles.** 40% test strength and 107 surviving boundary mutants show that covered
   code is often not actually checked.
4. **`GameSession` is a large, highly complex class** (841 lines, complexity 157) that every
   command goes through, which makes changes risky and testing hard.
5. **CI gives almost no quality feedback.** No coverage, mutation or static-analysis reporting or
   thresholds.
6. **Strengths:** clean package structure with the rules separated from the UI, seeded randomness
   through a single `Rng` abstraction (which makes deterministic tests possible), existing test
   helpers such as `ScriptedRng`, good Javadoc, and a deterministic headless replay tool.
