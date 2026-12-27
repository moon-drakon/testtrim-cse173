# TestTrim release verification

North South University · CSE173 Discrete Mathematics · Section 04 · Group 02

## Summary

Version 0.1.0 passed the local build and test runs on 2026-12-20, and hosted CI passed on the published commit. Still open: a manual check of native file dialogs on a second OS, member sign-off and the timed rehearsal.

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

We built two fresh copies of the source with Maven Wrapper 3.3.4 (Maven 3.9.11) and `.\mvnw.cmd -B -o clean verify` on Windows 11 Pro x64. All JVMs ran with `-XX:ActiveProcessorCount=2 -Xmx384m`. Both builds ran at the same time, so the build times are longer than a normal run and say nothing about solver speed.

| Toolchain | Unit passes | Integration passes | Failures / errors / skips | Maven result |
|---|---:|---:|---|---|
| Eclipse Temurin 21.0.12 | 115 | 19 | 0 / 0 / 0 | BUILD SUCCESS, 7 min 56 s |
| Microsoft OpenJDK 25.0.4 | 115 | 19 | 0 / 0 / 0 | BUILD SUCCESS, 8 min 31 s |

All six original S1 acceptance tests ran and passed on both JDKs. The integration counts include the healthy checkout, the blocked defective checkout, identity and stale-evidence checks, child-process cancellation, and the Swing checkout and CSV-export workflow. Both local CLI smoke commands exited zero on both packaged builds. Hosted CI on Ubuntu and Windows with Java 21 and 25 gave the same counts.

## Final recheck

On 2026-12-20 we compared the final sources, examples, sample data and `pom.xml` with the two clean-build copies, and they matched. The Surefire and Failsafe XML reports confirm the counts above. The packaged Java 25 build reproduced the exhaustive tallies and the S1 node counts. In that rerun the Java 25 4 × 4 median went from 67.642 to 104.215 ms; the report and slides keep the medians from the benchmark run below. The Java 21 checkout reruns again kept all 80 baseline lines, and the defective baseline again stopped with exit code 4.

We checked the report in Word and as an eight-page PDF, rendered all nine slides in PowerPoint and compared the notes with the speaker scripts. The [submission checklist](../deliverables/SUBMISSION-CHECKLIST.md) tracks the recording, rehearsal and publication steps.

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
- Measured checkout workflow: one JUnit process per test, fresh JaCoCo data for every run, line-to-block mapping and separate reruns of the reduced suites. The GUI exports the measured block matrix as a CSV that loads again. The test and line mapping behind it stays visible in the Testing Lab and the CLI output.
- Counting and disjoint-support bound comparison, with a deterministic requirement witness. The default exact solver uses counting pruning; the Research Lab and the `bounds` command run the version with both bounds.
- Keyboard operations for navigation, buttons, test chips, segmented controls and the editable matrix. The desktop window fits the work area and the contents scroll on smaller logical displays. Research cancellation checks the interrupt during enumeration and comparison.

## S1 and exhaustive research

The six S1 acceptance tests run normally. Two more S1 tests cover the 96,663 feasible suffix/target states of all 4,096 labeled 3 × 4 matrices, repeated-call determinism, unchanged masks and the high requirement bits. All 50,625 feasible 4 × 4 matrices were checked against the separate set-based BFS optimum for S1 witness admissibility. Exact results were compared before and after adding S1. The three BFS sweep shapes still give 102,400 matrix comparisons.

The comparison used seven timed passes after one warm-up per solver, alternating the order. Times are median milliseconds per full pass on one Windows machine with an Intel Core i3-7130U and 8 GB RAM. Benchmark JVM options were `-XX:ActiveProcessorCount=2 -Xmx384m`.

| Workload | Cases | Search nodes, counting → S1 | Pruned branches, counting → S1 | Temurin 21 median ms | OpenJDK 25 median ms |
|---|---:|---:|---:|---:|---:|
| Bundled samples | 7 | 3,698 → 41 | 3,185 → 16 | 0.277 → 0.417 | 0.263 → 0.466 |
| Feasible 3 × 4 | 3,375 | 9,704 → 8,906 | 4,307 → 3,791 | 8.684 → 18.528 | 12.638 → 20.660 |
| Feasible 4 × 3 | 2,401 | 6,565 → 5,701 | 2,052 → 1,488 | 6.071 → 21.803 | 7.091 → 16.087 |
| Feasible 4 × 4 | 50,625 | 182,778 → 144,018 | 82,387 → 54,679 | 47.739 → 71.933 | 71.150 → 108.285 |

All 56,408 instances in the comparison returned the same exact subset. The infeasible sample uses the coverable subset for its search-effort comparison. No instance visited more nodes. A skipped level never contributes a pruned-branch count. Every pass with S1 was slower at the median, even though it visited fewer nodes. The `bounds` command shows this trade-off; the default solver keeps counting pruning.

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

## Swing checks

We opened a real Swing window at forced JVM scales 1.0, 1.5 and 2.0, giving logical work areas of 1366 × 768, 911 × 512 and 683 × 384 pixels. At each scale, the window fit the work area, all eight Ctrl shortcut bindings opened the correct page, and the matrix Space action edited its focused cell. The measured export control could scroll fully into view at all three sizes. These checks called the Swing actions directly. Simulated key presses and native file dialogs could not be tested automatically, so a manual pass on Windows and another OS is still needed.

The integration test presses the Testing Lab export button, wrote the measured model through `CsvWriter`, and reloaded identical test IDs, block IDs and incidence sets with `CsvLoader`. Two CLI collections compiled with Temurin 21.0.12 produced byte-identical CSVs. Same-toolchain repetition also passed as an integration test on both JDKs.

The repository uses the MIT licence. Build output, JaCoCo data, JVM logs and personal notes are not committed. We scanned the text files and the document metadata for credentials and local paths and found none. Team names and student IDs appear on purpose. The public history starts with one initial commit.

### Screenshots

The 15 screenshots come from the packaged Windows application with a real JUnit/JaCoCo checkout run and a completed research study.

- [Declared coverage dashboard](screenshots/01-dashboard.png)
- [Reduction and measured matrix export](screenshots/10-testing-lab-reduction.png)
- [Measured source-line blocks](screenshots/12-testing-lab-matrix.png)
- [Controlled defect comparison](screenshots/13-testing-lab-fault-check.png)
- [Exhaustive research and lower bounds](screenshots/14-research-lab.png)

## Limits and open items

- Coverage retention is a comparison of measured source-line identities on the same checkout build. The full application can still have uncovered code. Equal line sets give no guarantee of branch coverage, assertions or fault detection.
- Up to 18 test rows and 60 requirements or measured blocks. The exact search remains exponential. Only the bundled checkout and its boundary-defect variant are supported in the Testing Lab.
- Local runs were on Windows. Hosted CI passed on Ubuntu and Windows. The desktop app has not been tried on Linux or macOS.
- Shibli explains the witness proof, the suffix restriction and the time versus node trade-off. Tasin reviews the witness and checkout results and checks the public report link. Hamim checks the desktop app on another OS.
- Each member records their own work and any assistance in [CONTRIBUTIONS.md](CONTRIBUTIONS.md).
