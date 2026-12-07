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
- `PackageCycleTest` checks for package cycles against a list of known ones (see below).
- Both run with `./mvnw test` and in CI.

## What it found

- All 8 rules in `ArchitectureTest` pass on the inherited code. The README's claims are true, and
  now they're enforced.
- The code has 41 package cycles: `engine` depends on `combat`, `entity` and `quest`, and each of
  those depends back on `engine` (also `entity <-> combat`, `quest <-> progression`). Cycles make
  classes hard to test alone. That's part of why `GameSession` is hard to unit test.
- Fixing all cycles is a big refactor, so the known cycles are listed in
  `src/test/resources/known-package-cycles.txt`. The build fails if a new cycle appears, or if a
  listed one is gone (so the list can only shrink).

## Problem found along the way

The first version used ArchUnit's `FreezingArchRule`, which stores the full violation text. It
failed as soon as the code was compiled by VS Code instead of Maven: the Eclipse compiler names
generated members differently (`$SWITCH_TABLE$`, `lambda$0`), so the same cycles looked new. The
store also listed some cycles more than once (73 entries for 41 cycles). The test now compares only
the slice names of each cycle, which doesn't depend on the compiler.

## Value

ArchUnit turned documented design rules into automatic checks. That matters most for an AI agent
working in the repo: if an agent adds `new Random()` or a JavaFX import to game code, CI fails right
away instead of the bug showing up later as a broken save.
