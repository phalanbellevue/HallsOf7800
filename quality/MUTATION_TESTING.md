# Mutation testing (issue #11)

PIT 1.30.1, default mutators, all classes (same setup as the baseline). Command:
`./mvnw clean test org.pitest:pitest-maven:mutationCoverage`

## Before and after

| | Baseline | After new tests |
|---|---|---|
| Tests | 14 | 221 |
| Mutants killed | 442 / 5199 (8.5%) | 1184 / 5202 (22.8%) |
| Mutants with no coverage | 4084 (78.6%) | 3147 (60.5%) |
| Test strength (killed / covered) | 40% | 58% |
| Mutation score, game rules only (no `ui`, `app`) | n/a | 36.7% |

The `ui` and `app` packages hold 1974 of the 5202 mutants and have no unit tests, which keeps the
whole-project score low. The game-rules score is the more useful number.

## By package (after)

| Package | Score | Test strength |
|---|---|---|
| effect | 95.7% | 97.1% |
| util | 58.8% | 64.4% |
| combat | 55.1% | 65.1% |
| world | 51.2% | 63.3% |
| quest | 50.8% | 58.6% |
| entity | 42.7% | 66.0% |
| item | 33.5% | 56.9% |
| engine | 33.2% | 56.4% |
| persist | 18.5% | 88.5% |
| gen | 11.8% | 24.2% |
| progression | 1.1% | 3.0% |

## How the survivors were used

After the first round of new tests (score 18.6%), the PIT XML report was grouped by class to find
code that tests ran but didn't check. The biggest findings:

- **`SplitMixRng`:** every test compared two runs that used the same generator, so breaking the
  generator broke both runs the same way and nothing failed. Fixed with golden-value tests,
  including the published SplitMix64 reference value for seed 0.
- **`FloorValidator`:** 0 of 32 mutants killed. The generator only produces valid floors, so no
  test ever showed a rule rejecting a bad one.
- **`EffectManager`, `CombatResolver`, `Player`:** boundary mutants (`<` vs `<=`) survived on shield
  breaking, crit rolls, hit chance clamps and hunger levels. Fixed with tests right at each limit.

## Remaining gaps

- `gen` (floor generation) is covered by replay tests but its output is barely checked.
- `progression` (achievements, scoring) is almost untested.
- `ui` and `app` are not unit tested.

After the feature and remaining fixes, the final run was 1269 / 5253 (24.2%), game rules 38.7%,
test strength 59%. CI fails if the whole-project score drops below 24% (`mutationThreshold` in
`pom.xml`).
