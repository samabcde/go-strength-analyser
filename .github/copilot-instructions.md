# Repository Overview

This is a Java 25 / Spring Boot CLI application that analyzes Go SGF files with KataGo and calculates a Go Strength Score (GSS). The application is also a Spring `CommandLineRunner`; the first argument selects the source mode:

- `kata_go`: parse an SGF, run KataGo through GTP, calculate move/game scores, and export results.
- `info`: reprocess existing exported analysis JSON files and print rank statistics.

Use JDK 25 for builds and tests. Gradle uses the Wrapper, so run all commands through `./gradlew`.
The KataGo implementation used by this project is [lightvector/KataGo](https://github.com/lightvector/KataGo).

# Build, Test, and Development Commands

```shell
# Build, test, and package
./gradlew build

# Run unit tests only (excludes classes matching *IntegrationTest*)
./gradlew unitTest

# Run integration tests only
./gradlew integrationTest

# Run one test class
./gradlew test --tests 'com.samabcde.analyse.MoveMetricTest'

# Run one test method
./gradlew test --tests 'com.samabcde.analyse.MoveMetricTest.testMethodName'

# Run the application with KataGo
./gradlew bootRun --args='kata_go -sgfName="name" -runTimeSec=10 --spring.profiles.active=dev'

# Reprocess analysis info files
./gradlew bootRun --args='info --spring.profiles.active=dev'

# Reprocess selected info files (comma-separated base names)
./gradlew bootRun --args='info -infoName="name1,name2" --spring.profiles.active=dev'
```

For local KataGo runs:

1. Install KataGo and JDK 25.
2. Copy `config/application-dev.local.example.properties` to `config/application-dev.local.properties`.
3. Set the KataGo binary, model, GTP config, SGF, output, and analysis-info paths in the local file.
4. Use `--spring.profiles.active=dev`; `application-dev.properties` imports the optional local file and Spring config should not be changed for machine-specific paths.

The CI workflow runs `./gradlew build` on JDK 25.

# Architecture and Data Flow

- `GoStrengthAnalyserApplication` starts Spring Boot.
- `RunKataGo` is the CLI entry point and dispatches `KATA_GO` versus `INFO`.
- `KataGoFactory` starts KataGo as a GTP process using the configured binary, model, config, and `reportAnalysisWinratesAs=SIDETOMOVE`.
- `RunKataGo`/`engine/execute/*` coordinate KataGo readiness and three concurrent concerns: reading GTP output, checking process readiness/error state, and replaying/undoing SGF moves while requesting analysis.
- `SgfParser` converts SGF moves to KataGo GTP commands and back to SGF coordinates.
- `MoveMetricExtractor` parses KataGo `info` lines into win rate, score lead, best move, and ranked principal variations.
- For every played position, `RunMoveExecutor` analyzes three targets: the actual candidate move, KataGo's AI move, and pass.
- `FormulaV1`/`MoveMetricsScoreCalculator` normalize candidate, AI, and pass metrics into move scores, then aggregate black/white game scores. The README's formula and V1 behavior are the source of this scoring logic.
- `AnalyseInfoExporter`/`AnalyseInfoImporter` persist intermediate analysis JSON. `AnalyseResultExporter` emits text, JSON, and an SGF with `_with_analyse.sgf`.

# Repository-Specific Conventions

- Configuration properties are split by prefix:
  - `path.*` in `ApplicationConfig` maps KataGo resources and input/output folders.
  - `analysis.sgf.max-variations` in `SgfAnalysisConfig` controls complete PV branches; valid range is `0` to `3`.
- Machine-local `path.*` values belong in `config/application-dev.local.properties`, which is Git-ignored. Do not put local paths in `src/main/resources/application.properties`.
- `AnalyseTarget` distinguishes `CANDIDATE`, `AI`, and `PASS` metrics. Preserve all three in a move metric set; formula and aggregation code expect them.
- `AnalyseKey` links a metric result to target, move number, and move coordinate. Coordinate/result mismatches should fail explicitly rather than being silently accepted.
- Numerical analysis uses `BigDecimal`; avoid introducing `double` arithmetic into scoring calculations.
- The root move (move number `0`) is the starting-position analysis. Played moves are numbered from `1`.
- The mover-relative fields in exported `XGSA` data must be derived as if positive deltas favor the player who moved:
  - Black: differences are Black's raw win-rate/score-lead changes.
  - White: negate those same Black-perspective differences.
- Exported SGF keeps the played game as the main line:
  - `SBKV` remains as the compatibility property.
  - `XGSA` contains versioned metrics for each played move.
  - Rank-best variations are complete alternating SGF branches, with an `XGSA` metadata node on each branch.
- When changing SGF coordinate or move-matching behavior, account for KataGo GTP coordinates versus SGF coordinates and board-size inversion. `SgfParser.toMoveCommands` and `AnalyseResultExporter.toSgfMove` are the central conversion points.
- Integration tests use `FakeKataGo` and mock `KataGoFactory`; unit tests are separated by the custom `unitTest` and `integrationTest` Gradle tasks.
