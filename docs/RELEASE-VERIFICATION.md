# TestTrim technical release verification

North South University · CSE173 Discrete Mathematics · Section 04 · Group 02

## Release verdict

The technical release candidate passed the local verification gates on 2026-12-20. Hosted CI passed on the published initial commit. Manual native dialog and cross-OS desktop checks, member sign-off and the timed rehearsal remain open.

## Hosted CI

[CI run 50601722343](https://github.com/moon-drakon/testtrim-cse173/actions/runs/50601722343) on commit `67517d5`, 2026-12-20:

| Job | Unit tests | Integration tests | Result |
|---|---|---|---|
| ubuntu-latest, Java 21 | 115 | 19 | Pass |
| ubuntu-latest, Java 25 | 115 | 19 | Pass |
| windows-latest, Java 21 | 115 | 19 | Pass |
| windows-latest, Java 25 | 115 | 19 | Pass |

Every job reported zero failures, errors and skips.

## Clean verification

Both fresh source copies used Maven Wrapper 3.3.4 with Maven 3.9.11, a cached dependency set and `.\mvnw.cmd -B -o clean verify` on Windows 11 Pro x64. The build JVM and child JVMs inherited `-XX:ActiveProcessorCount=2 -Xmx384m` to limit resource contention. Build times reflect concurrent local verification and are separate from the solver benchmarks.

| Toolchain | Unit passes | Integration passes | Failures / errors / skips | Maven result |
|---|---:|---:|---|---|
| Eclipse Temurin 21.0.12 | 115 | 19 | 0 / 0 / 0 | BUILD SUCCESS, 7 min 56 s |
| Microsoft OpenJDK 25.0.4 | 115 | 19 | 0 / 0 / 0 | BUILD SUCCESS, 8 min 31 s |

All six original S1 acceptance tests ran and passed on both JDKs. The integration counts include the healthy checkout, the blocked defective checkout, identity and stale-evidence checks, child-process cancellation, and the Swing checkout and CSV-export workflow. Both local CLI smoke commands exited zero on both packaged builds. Hosted CI on Ubuntu and Windows with Java 21 and 25 gave the same counts.

## Submission audit recheck

On 2026-12-20, the submitted Java sources, example sources, sample data and Maven build file matched the two retained clean-build source snapshots. The original Surefire and Failsafe XML confirmed the counts above. The packaged Java 25 research and bounds commands reproduced the exhaustive tallies and the S1 work counters. In this audit run the Java 25 4 × 4 median rose from 67.642 to 104.215 ms. The report and slides retain the original recorded benchmark medians. The packaged Java 21 checkout reruns again retained all 80 baseline lines. The boundary-defect baseline again stopped optimization with exit 4.

The report was checked in Word and as an eight-page PDF. All nine slides were rendered in PowerPoint and their notes checked against the speaker scripts. The academic files describe TestTrim 0.1.0. See the [submission checklist](../deliverables/SUBMISSION-CHECKLIST.md) for recording, rehearsal and publication gates.

## Reproduce

Use a JDK, including javac. The wrapper pins Maven 3.9.11 and the build targets Java 21. Maven fetches dependencies on a first build. After packaging, keep the jar and its adjacent lib directory together. The Testing Lab uses the bundled checkout fixture, JUnit Platform Console 1.13.4 and JaCoCo 0.8.16.

```powershell
.\mvnw.cmd -B clean verify
java -jar target/testtrim.jar
java -jar target/testtrim.jar solve greedy-counterexample
java -jar target/testtrim.jar verify greedy-counterexample T3,T4
java -Xmx512m -jar target/testtrim.jar research 3 4 3 5 4 3 4 4 4 5 5 4
java -Xmx512m -jar target/testtrim.jar bounds 7
java -jar target/testtrim.jar lab checkout --work target/checkout-check --csv target/checkout-matrix.csv
java -jar target/testtrim.jar lab checkout-defect --work target/defect-check
java -Xmx512m -jar target/testtrim.jar --capture target/screenshots
```

On Linux or macOS, use `sh ./mvnw -B clean verify` for the build. Use `-o` only after the wrapper, plugins and dependencies are cached. The defect command should exit 4. Runtime estimates include JVM startup and depend on the machine.

## Completed scope

- Declared CSV workflow with editable relations, exact and greedy explanations, witnesses and infeasibility labels.
- Measured checkout workflow with isolated JUnit processes, fresh JaCoCo evidence, line/block mapping and separate reduced reruns. The GUI exports the measured block relation as a reloadable CSV. Its provenance and test/line mapping remain in the Testing Lab and CLI evidence.
- Counting and disjoint-support comparison, with a deterministic requirement witness. The standard Exact solver uses counting pruning. The Research Lab and bounds command exercise the enhanced configuration.
- Keyboard operations for navigation, buttons, test chips, segmented controls and the editable matrix. The desktop window fits the work area and the contents scroll on smaller logical displays. Research cancellation checks the interrupt during enumeration and comparison.

## S1 and exhaustive research

The six S1 acceptance tests run normally. Two more S1 tests cover the 96,663 feasible suffix/target states of all 4,096 labeled 3 × 4 matrices, repeated-call determinism, unchanged masks and the high requirement bits. All 50,625 feasible 4 × 4 matrices were checked against the separate set-based BFS optimum for S1 witness admissibility. Exact selection was independently compared before and after adding S1. The earlier three BFS sweep shapes still accounted for 102,400 matrix comparisons.

The comparison used seven timed passes after one warm-up per solver, alternating the order. Times are median milliseconds per full pass on one Windows machine with an Intel Core i3-7130U and 8 GB RAM. Benchmark JVM options were `-XX:ActiveProcessorCount=2 -Xmx384m`.

| Workload | Cases | Search nodes, counting → S1 | Pruned branches, counting → S1 | Temurin 21 median ms | OpenJDK 25 median ms |
|---|---:|---:|---:|---:|---:|
| Bundled samples | 7 | 3,698 → 41 | 3,185 → 16 | 0.277 → 0.417 | 0.263 → 0.466 |
| Feasible 3 × 4 | 3,375 | 9,704 → 8,906 | 4,307 → 3,791 | 8.684 → 18.528 | 12.638 → 20.660 |
| Feasible 4 × 3 | 2,401 | 6,565 → 5,701 | 2,052 → 1,488 | 6.071 → 21.803 | 7.091 → 16.087 |
| Feasible 4 × 4 | 50,625 | 182,778 → 144,018 | 82,387 → 54,679 | 47.739 → 71.933 | 71.150 → 108.285 |

All 56,408 instances in the comparison returned the same exact subset. The infeasible sample uses the coverable subset for its search-effort comparison. No instance visited more nodes. A skipped level never contributes a pruned-branch count. Each enhanced pass was slower at the observed medians, despite visiting fewer nodes. The paired bounds command separates this tradeoff from the default counting-based solver.

| Requirements × tests | Boolean matrices | Feasible matrices | Greedy uses more tests |
|---|---:|---:|---:|
| 3 × 4 | 4,096 | 3,375 | 0 |
| 3 × 5 | 32,768 | 29,791 | 0 |
| 4 × 3 | 4,096 | 2,401 | 24 |
| 4 × 4 | 65,536 | 50,625 | 768 |
| 4 × 5 | 1,048,576 | 923,521 | 15,384 |
| 5 × 4 | 1,048,576 | 759,375 | 22,440 |

All 2,203,648 matrices were enumerated. The six shapes produced 38,616 greedy losses, all with a maximum-gain tie and a worst gap of one. These tallies describe the tested shapes and the fixed tie rule.

## Real checkout

| Windows toolchain | Original JUnit | Baseline line coverage | Blocks | Greedy / exact | Actual reduced reruns |
|---|---|---:|---:|---:|---|
| Temurin 21.0.12 | 16 pass, 1 intentionally disabled | 80 / 81 | 33 | 10 / 10 | 10/10 pass each; exact same 80 lines |
| Microsoft OpenJDK 25.0.4 | 16 pass, 1 intentionally disabled | 80 / 81 | 34 | 10 / 10 | 10/10 pass each; exact same 80 lines |

This is 37.5% fewer passing tests, 100% retention of the baseline line set, and 80/81 total executable lines covered. In both matrices, independent enumeration found exactly one minimum: T02, T03, T04, T05, T06, T07, T08, T11, T14 and T15. The integration suite checks compression equivalence on all 65,536 subsets. The compiler-specific line attribution behind the 33 and 34 blocks is recorded in [TESTING.md](TESTING.md#phase-4-verification).

The full suite detected the free-delivery boundary defect. Both reduced suites missed it. Treating the defective variant as the original gives 15 passes, one intentionally disabled test and one failure at the threshold. The CLI returns 4 and does not optimize it.

## Swing and release review

The Windows probe used a real Swing window at forced JVM scales 1.0, 1.5 and 2.0, giving logical work areas of 1366 × 768, 911 × 512 and 683 × 384 pixels. At each scale, the window fit the work area, all eight Ctrl shortcut bindings opened the correct page, and the matrix Space action edited its focused cell. The measured export control could scroll fully into view at all three sizes. Verification exercised the Swing actions directly. Raw keyboard injection and automated native file dialog completion were inconclusive, so a manual pass on Windows and another OS remains.

The integration workflow exercised the Testing Lab export button, wrote the measured model through `CsvWriter`, and reloaded identical test IDs, block IDs and incidence sets with `CsvLoader`. Two CLI collections compiled with Temurin 21.0.12 produced byte-identical CSVs. Same-toolchain repetition also passed as an integration test on both JDKs.

The repository keeps the MIT licence and phase history. Generated builds, JaCoCo execution data, JVM diagnostics and personal working files are excluded from the release file list. A text and academic-file metadata scan found no common credential patterns or hard-coded user home paths. The intentionally supplied team identifiers are retained. The public repository starts from one initial commit. No earlier history was created.

### Actual application captures

The 15 refreshed screenshots use the packaged Windows application with a real JUnit/JaCoCo checkout run and a completed research study.

- [Declared coverage dashboard](screenshots/01-dashboard.png)
- [Reduction and measured matrix export](screenshots/10-testing-lab-reduction.png)
- [Measured source-line blocks](screenshots/12-testing-lab-matrix.png)
- [Controlled defect comparison](screenshots/13-testing-lab-fault-check.png)
- [Exhaustive research and lower bounds](screenshots/14-research-lab.png)

## Limits and human sign-off

- Coverage retention is a comparison of measured source-line identities on the same checkout build. The full application can still have uncovered code. Equal line sets give no guarantee of branch coverage, assertions or fault detection.
- Up to 18 test rows and 60 requirements or measured blocks. The exact search remains exponential. Only the bundled checkout and its boundary-defect variant are supported in the Testing Lab.
- Shared Maven cache, Windows execution and local smoke tests establish the evidence below. Hosted GitHub Actions passed on Ubuntu and Windows. A Linux or macOS desktop run is still open.
- Shibli should explain the witness proof, suffix restriction and measured time/effort tradeoff. Tasin should independently review the witness and checkout evidence and verify the public report link when authorized. Hamim should confirm desktop accessibility on another OS and record the exact 60-second demo after the evidence is frozen.
- Each member should record their own actual work and assistance. The existing academic PDF, DOCX and PPTX remain drafts. Publication, final academic formatting and the timed spoken rehearsal are separate human gates.
