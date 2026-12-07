# AGENTS.md

Instructions for AI agents working in this repo.

## Before you start

Read `README.md`, `BUGS.md`, `FEATURES.md` and `quality/BASELINE.md`. Work on one GitHub Issue at
a time and stay inside its scope.

## Commands

```bash
./mvnw clean compile                              # build
./mvnw test                                       # unit tests + JaCoCo report
./mvnw test -Dtest=ClassName#method               # one test
./mvnw clean verify                               # tests + coverage gate + SpotBugs gate (same as CI)
./mvnw org.pitest:pitest-maven:mutationCoverage   # mutation testing (run after test)
```

## Rules

1. **Bugs:** write a test that fails because of the bug first. Then fix it. Then show the test passes.
2. **Never** delete or weaken an existing test, or lower a threshold in `pom.xml`, to make the build pass.
3. **Randomness:** game code only uses `session.rng(RandomStream.X)`. No `Math.random()`,
   `java.util.Random`, system time, or `HashMap`/`HashSet` iteration order in game logic.
   Don't add or remove random draws in existing code paths. That changes every seed.
4. **Saves and replays:** a save is a list of recorded actions replayed through `ReplayRunner`.
   Any change to commands, `GameSession.submit`, recording or `CommandCodec` must keep old run
   records replaying the same, unless the Issue says otherwise. Add a replay test.
5. **Layering:** packages other than `ui` and `app` must not use JavaFX. `ArchitectureTest` and
   `PackageCycleTest` (ArchUnit) enforce this and the randomness rules. Don't add lines to
   `src/test/resources/known-package-cycles.txt` to make them pass. Only remove fixed cycles.
6. **Tests:** use `FixedFloorSource` for small hand-drawn floors and `ScriptedRng` to control
   random results. Assert on outcomes (HP, position, inventory, messages), not just that code ran.
7. Keep changes small. Don't reformat unrelated code. Don't add dependencies without asking.
8. Run `./mvnw clean verify` before saying you're done. Report what changed, which tests you
   added and the result.

## Commits and Issues

- One logical change per commit, with the Issue number: `Check pack space before charging in Shop.buy (#4)`.
- Put `Fixes #N` in a PR or commit only after the fix is verified by a test.
- Write Javadoc for public methods. Keep wording plain.
