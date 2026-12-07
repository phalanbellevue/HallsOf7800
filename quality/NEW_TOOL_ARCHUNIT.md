# New SQA tool: ArchUnit

## Why ArchUnit

The design of this game depends on a few rules that nothing checked:

- The README says the game rules have no JavaFX dependency.
- Saves are replays, so the game must only use the seeded `Rng` streams. One call to
  `Math.random()` or the clock would make saves load differently.
- Commands must live in `engine` so `CommandCodec` can record and replay them.

Coverage, PIT and SpotBugs don't check any of this. ArchUnit checks the structure of the compiled
code and runs as normal JUnit tests, so it fits into `mvn verify` and CI with no extra setup.

## How it's used

- Dependency: `com.tngtech.archunit:archunit-junit5` (test scope) in `pom.xml`.
- `ArchitectureTest` has 8 rules: no JavaFX in game code, game code doesn't depend on `ui`/`app`,
  no unseeded randomness, no clock reads, no console printing, `util` and `world` stay at the bottom
  layer, and every `Command` lives in `engine` and ends in "Command".
- `PackageCycleTest` checks for package cycles. It's a frozen rule (see below).
- Both run with `./mvnw test` and in CI.

## What it found

- All 8 rules in `ArchitectureTest` pass on the inherited code. The README's claims are true, and
  now they're enforced.
- The code has 73 package cycles (recorded by the frozen rule): `engine` depends on `combat`, `entity` and `quest`, and each of
  those depends back on `engine` (also `entity <-> combat`, `quest <-> progression`). Cycles make
  classes hard to test alone. That's part of why `GameSession` is hard to unit test.
- Fixing all cycles is a big refactor, so the rule is frozen: current cycles are stored in
  `src/test/resources/archunit_store/` and the build fails only if someone adds a new one.

## Value

ArchUnit turned documented design rules into automatic checks. That matters most for an AI agent
working in the repo: if an agent adds `new Random()` or a JavaFX import to game code, CI fails right
away instead of the bug showing up later as a broken save.
