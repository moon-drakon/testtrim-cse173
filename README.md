# TestTrim

**An Explainable Test-Suite Minimizer Using Set Cover**

TestTrim is a Java 21 desktop and command-line tool that removes redundant tests while keeping a coverage target. It treats test-suite minimization as minimum set cover over a finite relation R ⊆ T × U. It compares Greedy Set Cover with an exact minimum, checks every answer with an independent verifier, and runs the reduced suite again on real JUnit tests measured with JaCoCo.

Course project for CSE173 Discrete Mathematics, North South University, Section 04, Group 02. Version 0.1.0.

![Testing Lab reduction view](docs/screenshots/10-testing-lab-reduction.png)

## Key results

All figures come from local runs on 2026-12-20. See [Release verification](docs/RELEASE-VERIFICATION.md) for the full record.

| Result | Value |
|---|---|
| Real checkout suite | 16 passing JUnit tests reduced to 10 (37.5% fewer), unique minimum of size 10 |
| Baseline line retention | Both reduced suites reran 10/10 passing and covered all 80 baseline lines |
| Total application line coverage | 80 of 81 executable lines (unchanged by reduction) |
| Controlled defect | Detected by the full suite, missed by both reduced suites |
| Greedy versus exact | Demo dataset: greedy 3 tests, minimum 2. Greedy lost on 38,616 of 2,203,648 enumerated matrices |
| Oracle checks | 102,400 matrices compared with a breadth-first-search oracle |
| Disjoint-support bound (S1) | Feasible 4 × 4 workload: 182,778 → 144,018 search nodes (21.2% fewer), same subset on all 56,408 instances, slower median time |
| Automated tests | 115 unit and 19 integration tests pass on JDK 21.0.12 and 25.0.4, no skips |

## Contents

- [Problem and motivation](#problem-and-motivation)
- [Features](#features)
- [Mathematical foundations](#mathematical-foundations)
- [Greedy versus exact](#greedy-versus-exact)
- [Disjoint-support lower bound](#disjoint-support-lower-bound)
- [Real JUnit and JaCoCo workflow](#real-junit-and-jacoco-workflow)
- [Real optimization results](#real-optimization-results)
- [Controlled defect experiment](#controlled-defect-experiment)
- [Architecture](#architecture)
- [Installation and running](#installation-and-running)
- [Automated testing](#automated-testing)
- [Reproducing the research](#reproducing-the-research)
- [Development roadmap](#development-roadmap)
- [Team and contributions](#team-and-contributions)
- [Limitations](#limitations)
- [Future development](#future-development)
- [Documentation and deliverables](#documentation-and-deliverables)
- [References](#references)

## Problem and motivation

Regression suites grow with every change. Running all of them costs time, so teams keep a subset that still exercises every requirement. Choosing the smallest such subset is the set cover problem, which is NP-hard (Karp, 1972). Practical tools use a greedy rule.

A greedy suite can look optimal because no single test can be removed from it. That property, inclusion-minimality, is weaker than minimum size. TestTrim makes the difference visible and proves which answer is the minimum. It also shows a second, practical gap: a reduced suite can keep every measured line and still miss a defect.

## Features

**Mathematics Lab (declared coverage)**

- Loads a coverage CSV or an edited Boolean matrix. Malformed input is rejected with a line number.
- Runs Greedy Set Cover with a fixed natural-order tie rule and records every step.
- Runs exact subset search by increasing size, so the first cover found is a minimum.
- Verifies any suite with plain `java.util.Set` operations and names a witness for each uncovered requirement.
- Explains redundant and necessary tests, counting bounds and power-set counts.

**Real Testing Lab (measured coverage)**

- Compiles the bundled checkout service (8 source files, 17 JUnit tests) at runtime.
- Runs each passing test alone in its own JVM with the JaCoCo agent and builds the matrix from measured source lines.
- Blocks optimization when the original suite has failures, errors or unexpected skips.
- Reruns the Greedy and Exact suites with JaCoCo and compares their line sets with the baseline.
- Runs the full and reduced suites against a variant with a known boundary defect.
- Exports the measured matrix as a CSV that the Dataset Manager can reload.

**Algorithm Research Lab**

- Solves every Boolean matrix of six small shapes with greedy and exact search.
- Compares exact search with the counting bound and with max(counting, disjoint-support): nodes, pruned branches and median time.

| Dashboard | Algorithm comparison | Research Lab |
|---|---|---|
| ![Dashboard](docs/screenshots/01-dashboard.png) | ![Comparison](docs/screenshots/04-algorithm-comparison.png) | ![Research Lab](docs/screenshots/14-research-lab.png) |

## Mathematical foundations

- T is the set of tests (|T| = n) and U the set of requirements (|U| = m).
- R ⊆ T × U is the coverage relation. C(t) = { r ∈ U : (t, r) ∈ R }.
- A suite S ⊆ T is a **cover** when ∀r ∈ U ∃t ∈ S : r ∈ C(t).
- The negation, ∃r ∈ U ∀t ∈ S : r ∉ C(t), names a **witness** of failure.
- S is **inclusion-minimal** when no proper subset is a cover. S is **minimum** when no cover is smaller.

Each C(t) is stored as one 64-bit mask, so a union is a bitwise OR and |C(t)| is `Long.bitCount`. Limits are 18 tests and 60 requirements. Proofs, complexity and the line-block equivalence are in [MATHEMATICS.md](docs/MATHEMATICS.md).

## Greedy versus exact

Demonstration dataset ([data/greedy-counterexample.csv](data/greedy-counterexample.csv)):

|    | R1 | R2 | R3 | R4 | R5 | R6 | R7 | R8 | R9 | R10 |
|----|----|----|----|----|----|----|----|----|----|-----|
| T1 | 1  | 1  | 1  |    |    | 1  | 1  | 1  |    |     |
| T2 |    |    |    | 1  | 1  |    |    |    | 1  |     |
| T3 | 1  | 1  | 1  | 1  | 1  |    |    |    |    |     |
| T4 |    |    |    |    |    | 1  | 1  | 1  | 1  | 1   |

- **Greedy** picks T1 (+6), T2 (+3), T4 (+1): three tests. Each has a unique requirement, so the suite is inclusion-minimal.
- **Exact** search skips sizes 0 and 1 by the counting bound ⌈10 / 6⌉ = 2 and finds {T3, T4} at size 2.
- **Why 2 is the minimum:** only T4 covers R10, T4 misses R1 to R5, so a second test is required.

Exact search visits k-subsets in lexicographic order for k = 0, 1, 2, ... Every smaller size is ruled out before size k starts, so the first cover is a minimum and the lexicographically first among minimum covers.

## Disjoint-support lower bound

Task S1 adds a second lower bound to the exact search.

- The **support** of requirement r over the available tests A is sup(r) = { t ∈ A : r ∈ C(t) }.
- If requirements r₁, ..., r_k have **pairwise disjoint** supports, every cover needs at least k tests.
- **Proof.** For each rᵢ pick a covering test f(rᵢ) ∈ S ∩ sup(rᵢ). If f(rᵢ) = f(rⱼ) for i ≠ j, that test lies in sup(rᵢ) ∩ sup(rⱼ) = ∅. So f is injective and |S| ≥ k.
- **Heuristic.** Sort requirements by support size, then by index. Keep a requirement when its support shares no test with the supports already kept. The result is deterministic and valid. It is not guaranteed to be a largest packing.
- **Combination.** The solver uses max(counting, packing). The maximum of two valid bounds is valid. The sum is not, because both bounds count the same tests.
- **Suffix restriction.** At a search node only tests after the current index are available, so supports use `masks[from..]` only.

Measured on one Windows laptop (Intel Core i3-7130U), seven timed passes after one warm-up, median per full pass:

| Workload | Instances | Search nodes | Pruned branches | Median ms, JDK 21 | Median ms, JDK 25 |
|---|---:|---:|---:|---:|---:|
| Bundled samples | 7 | 3,698 → 41 | 3,185 → 16 | 0.277 → 0.417 | 0.263 → 0.466 |
| Feasible 3 × 4 | 3,375 | 9,704 → 8,906 | 4,307 → 3,791 | 8.684 → 18.528 | 12.638 → 20.660 |
| Feasible 4 × 3 | 2,401 | 6,565 → 5,701 | 2,052 → 1,488 | 6.071 → 21.803 | 7.091 → 16.087 |
| Feasible 4 × 4 | 50,625 | 182,778 → 144,018 | 82,387 → 54,679 | 47.739 → 71.933 | 71.150 → 108.285 |

The bound removed search nodes and never changed the selected subset. It also made each measured workload slower at the median. Evaluating the extra bound requires building and sorting supports. The default Exact solver therefore keeps counting pruning. `testtrim bounds` and the Research Lab run the enhanced configuration.

## Real JUnit and JaCoCo workflow

1. Compile the checkout example with `javac --release 21` and fingerprint the class files.
2. Run the full suite once with JaCoCo. Stop if any test fails, errors or is skipped unexpectedly.
3. Run each passing test alone: `java -javaagent:jacocoagent.jar ... --select-method Class#method`.
4. Mark a source line covered when JaCoCo reports it partly or fully covered.
5. Set the target to the lines the full suite covers. Check that the union of per-test coverage equals it.
6. Merge lines with identical covering-test sets into blocks. A suite covers every line exactly when it covers every block, so the minimum does not change.
7. Solve with Greedy and Exact, then rerun each reduced suite with JaCoCo and compare line sets.

## Real optimization results

| Windows toolchain | Original JUnit | Lines covered / executable | Blocks | Greedy / Exact | Reduced reruns |
|---|---|---:|---:|---:|---|
| Temurin 21.0.12 | 16 pass, 1 disabled | 80 / 81 | 33 | 10 / 10 | 10/10 pass, same 80 lines |
| Microsoft OpenJDK 25.0.4 | 16 pass, 1 disabled | 80 / 81 | 34 | 10 / 10 | 10/10 pass, same 80 lines |

Exact selected T02, T03, T04, T05, T06, T07, T08, T11, T14, T15, the unique minimum. Greedy selected the same ten tests in a different order.

Four coverage terms stay separate:

- **Declared coverage:** a requirement matrix typed or loaded by the user.
- **Measured line coverage:** source lines JaCoCo reports as executed.
- **Baseline retention:** the reduced suites keep 100% of the 80 lines the full suite covers.
- **Total application coverage:** 80 of 81 executable lines. `DeliveryCalculator.java:10` is not covered by any test.

The block count differs by toolchain. The JDK 25 compiler maps one bytecode offset in `DeliveryCalculator` to a different line, so line 14 gets a different set of covering tests and forms one extra block. Compare matrices only within one recorded toolchain. Details are in [TESTING.md](docs/TESTING.md#phase-4-verification).

## Controlled defect experiment

The `checkout-defect` variant changes the free-delivery rule from `>=` to `>` at 2,000 Tk.

| Suite | Result on the defect |
|---|---|
| Full suite (16 tests) | Detects it: `deliveryIsFreeFromExactlyTwoThousandTaka` fails (expected 0, got 6000) |
| Greedy suite (10 tests) | Misses it |
| Exact suite (10 tests) | Misses it |

Keeping every baseline line does not keep fault detection. A test can execute a line without checking the value at the boundary. When the defective variant is the original suite, TestTrim blocks optimization and exits with code 4.

![Fault check](docs/screenshots/13-testing-lab-fault-check.png)

## Architecture

![Architecture](docs/diagrams/architecture.png)

| Package | Responsibility |
|---|---|
| `model` | `CoverageModel`: the relation as sets and as 64-bit masks |
| `io` | CSV loading and writing, bundled samples |
| `algorithms` | Greedy, exact search, lower bounds, exhaustive study, bound comparison |
| `verification` | Set-based coverage verifier and bound witness validator |
| `lab` | Workspace, JUnit runner, JaCoCo line coverage, measured matrix |
| `ui` | Swing application, eight pages |
| `cli` | Command-line interface and lab command |

More detail: [ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Installation and running

Requirements: a JDK 21 or newer, including `javac`. The Testing Lab compiles code at runtime, so a JRE is not enough. Tested on Windows 11 with Eclipse Temurin 21.0.12 and Microsoft OpenJDK 25.0.4. The Maven Wrapper downloads Maven 3.9.11 and the dependencies on first use.

Build on Windows (PowerShell):

```powershell
.\mvnw.cmd -B clean verify
```

Build on Linux:

```sh
sh ./mvnw -B clean verify
```

The same wrapper command is expected to work on macOS. macOS and the Linux desktop GUI have not been checked by hand.

Start the desktop app:

```sh
java -jar target/testtrim.jar
```

Ctrl+1 to Ctrl+8 switch pages. Tab reaches controls, Enter or Space activates them, and the arrow keys change a segmented option. In the coverage matrix, move with the arrows and press Space to edit a cell. Keep `target/testtrim.jar` next to `target/lib/`.

Command line:

```sh
java -jar target/testtrim.jar solve greedy-counterexample
java -jar target/testtrim.jar verify greedy-counterexample T3,T4
java -jar target/testtrim.jar lab checkout --work target/checkout-evidence --csv target/checkout-matrix.csv
java -jar target/testtrim.jar lab checkout-defect
java -jar target/testtrim.jar bounds 7
java -jar target/testtrim.jar benchmark max-size
```

Exit codes: 0 success, 2 infeasible dataset, 3 suite rejected or coverage not preserved, 4 original suite blocked, 64 usage error, 65 invalid input, 70 lab error.

CSV format:

```
# Lines starting with # are comments.
requirements,R1,R2,R3,R4
T1,R1,R3
T2,R3,R4
T3,R1,R2
T4
```

## Automated testing

`clean verify` runs two phases. Surefire runs the unit tests. Failsafe runs the `*IT` classes, which start real JVMs, so the full run takes several minutes.

| Toolchain | Unit | Integration | Failures / errors / skips |
|---|---:|---:|---|
| Eclipse Temurin 21.0.12 | 115 pass | 19 pass | 0 / 0 / 0 |
| Microsoft OpenJDK 25.0.4 | 115 pass | 19 pass | 0 / 0 / 0 |

The suite includes the BFS oracle sweep, the six S1 acceptance tests, an exhaustive S1 check over 96,663 suffix and target states, real checkout runs, the blocked defective baseline, stale-evidence and timeout checks, and the Swing Testing Lab workflow. GitHub Actions runs the build on Ubuntu and Windows with JDK 21 and 25. All four jobs passed on the published commit ([run](https://github.com/moon-drakon/testtrim-cse173/actions/runs/50601722343)). See [TESTING.md](docs/TESTING.md).

## Reproducing the research

```sh
java -Xmx512m -jar target/testtrim.jar research 3 4 3 5 4 3 4 4 4 5 5 4
java -Xmx512m -jar target/testtrim.jar bounds 7
```

| Requirements × tests | Matrices | Feasible | Greedy uses more tests |
|---|---:|---:|---:|
| 3 × 4 | 4,096 | 3,375 | 0 |
| 3 × 5 | 32,768 | 29,791 | 0 |
| 4 × 3 | 4,096 | 2,401 | 24 |
| 4 × 4 | 65,536 | 50,625 | 768 |
| 4 × 5 | 1,048,576 | 923,521 | 15,384 |
| 5 × 4 | 1,048,576 | 759,375 | 22,440 |

Every greedy loss in these shapes involved a tie for the largest gain, and the worst gap was one test. These counts describe the tested shapes and the fixed tie rule. Search-node counts are deterministic. Times depend on the machine and JIT state.

## Development roadmap

Dates below reflect recorded local milestones and verification runs. Publication and team sign-off are tracked separately.

### Milestone 1: Setup and Mathematical Foundation

- [x] Maven project, Java 21 target and Maven Wrapper (2026-12-20)
- [x] Coverage relation model, CSV loader with line-numbered errors, natural ID order (2026-12-20)
- [x] Demonstration dataset: greedy 3 tests, minimum 2 (2026-12-20)
- [x] GitHub Actions workflow for Ubuntu and Windows, JDK 21 and 25 (2026-12-20)
- [x] Hosted CI: four jobs, 115 unit and 19 integration tests each (2026-12-20)

### Milestone 2: Algorithm Research and Independent Audit

- [x] Greedy and exact solvers, plain and pruned search, set-based verifier, BFS oracle (2026-12-20)
- [x] Exhaustive study over six shapes, 2,203,648 matrices (2026-12-20)
- [x] Independent audit of the first build: 79 tests passing on JDK 21 and 25 (2026-12-20)

### Milestone 3: Real Testing Integration and Product Development

- [x] Checkout example with 17 JUnit tests and a boundary-defect variant (2026-12-20)
- [x] Per-test JaCoCo collection, measured matrix, reduction, rerun and baseline check (2026-12-20)
- [x] Fault check: the full suite detects the defect, both reduced suites miss it (2026-12-20)
- [x] Testing Lab and Research Lab pages, mode labels, unsaved-change prompts, shortcuts (2026-12-20)
- [x] Measured matrix CSV export and reload (task A1, 2026-12-20)

### Milestone 4: Technical Hardening and Mathematical Enhancement

- [x] Hardening for infeasible output, CSV round trips, research limits and measured reruns (2026-12-20)
- [x] Lower-bound interface, solver contract test and comparison harness (2026-12-20)
- [x] Disjoint-support lower bound with all six S1 acceptance tests enabled and passing (task S1, 2026-12-20)
- [x] Nodes, pruned branches and paired medians compared on JDK 21 and 25 (2026-12-20)
- [x] Swing actions and forced 100%, 150% and 200% scaling checked on Windows (task A2, 2026-12-20)
- [x] Final local verification: 115 unit and 19 integration passes per JDK, no skips (2026-12-20)
- [ ] Tasin's personal review of S1 and reproducibility sign-off (tasks V2, V3)
- [ ] Manual keyboard-only walkthrough and native Open/Save dialogs on Windows and a second OS

### Milestone 5: Final Academic Delivery and Publication

- [x] Eight-page report (DOCX and PDF) and nine-slide presentation audited against the local release evidence (2026-12-20)
- [x] Speaker scripts, demo voice-over and recording checklist written (2026-12-20)
- [ ] Team review of the report and slides
- [ ] Contribution record completed by each member
- [x] 60-second demo video built from real application footage, timed to 1,800 frames (2026-12-20)
- [ ] Stopwatch rehearsal: 60-second video and three 160-second speaking slots with transitions
- [x] Public GitHub repository and v0.1.0 release (2026-12-20)

Deferred by the feature freeze: PIT mutation testing, external Java projects, weighted set cover, a second defect variant (task V1).

## Team and contributions

| Member | ID | Role |
|---|---|---|
| Shibli Rahman Moon | 2534187042 | Core Algorithm and Mathematical Research Lead |
| Tazrian Islam Tasin | 2412569042 | Research, Testing and Verification Lead |
| Mohammad Hamim | 2422371642 | Application and System Integration Lead |

Roles are assigned responsibilities. Personal work and the disclosure of AI coding assistance are recorded separately in [CONTRIBUTIONS.md](docs/CONTRIBUTIONS.md). Task briefs and completion criteria are in [docs/tasks](docs/tasks/README.md).

## Limitations

- Line coverage is a weak proxy for fault detection. The defect experiment shows one concrete case.
- The Testing Lab supports the bundled checkout example and its defect variant only. Arbitrary external Java projects are not supported.
- Exact search is exponential. The limits of 18 tests and 60 requirements or blocks keep it practical.
- The greedy tie rule is fixed. Other rules can give different suites.
- One defect variant is a demonstration, not a fault-detection study.
- Timings come from one Windows laptop and include JIT effects. Node counts are the portable measure.
- macOS and a manual desktop pass on a second OS have not been run.

## Future development

- Mutation testing (for example PIT) to measure fault-detection retention.
- Weighted set cover, so each test carries its execution cost.
- Support for external Maven projects.
- A cheaper incremental support computation, so the S1 bound can pay for itself in time as well as nodes.

## Documentation and deliverables

- [MATHEMATICS.md](docs/MATHEMATICS.md): model, proofs, complexity, line blocks, lower bounds
- [ARCHITECTURE.md](docs/ARCHITECTURE.md): packages, data flow, lab pipeline, design decisions
- [TESTING.md](docs/TESTING.md): test plan and observed results by phase
- [RELEASE-VERIFICATION.md](docs/RELEASE-VERIFICATION.md): final verification evidence
- [CONTRIBUTIONS.md](docs/CONTRIBUTIONS.md): roles, records and assistance disclosure
- [Final report (PDF)](deliverables/TestTrim-Report.pdf) and [DOCX](deliverables/TestTrim-Report.docx)
- [Presentation (PPTX)](deliverables/TestTrim-Presentation.pptx)
- [Speaker scripts](deliverables/Presentation-Scripts.md) and [demo script](deliverables/Demo-Script.md)
- [Demo video (MP4)](https://github.com/moon-drakon/testtrim-cse173/releases/tag/v0.1.0), attached to the v0.1.0 release
- [Submission checklist](deliverables/SUBMISSION-CHECKLIST.md)

## References

1. R. M. Karp. Reducibility among combinatorial problems. In *Complexity of Computer Computations*, Plenum Press, 1972, pp. 85–103.
2. D. S. Johnson. Approximation algorithms for combinatorial problems. *Journal of Computer and System Sciences* 9(3), 1974, pp. 256–278.
3. V. Chvátal. A greedy heuristic for the set-covering problem. *Mathematics of Operations Research* 4(3), 1979, pp. 233–235.
4. M. J. Harrold, R. Gupta and M. L. Soffa. A methodology for controlling the size of a test suite. *ACM TOSEM* 2(3), 1993, pp. 270–285.
5. G. Rothermel, M. J. Harrold, J. von Ronne and C. Hong. Empirical studies of test-suite reduction. *Software Testing, Verification and Reliability* 12(4), 2002, pp. 219–249.
6. S. Yoo and M. Harman. Regression testing minimization, selection and prioritization: a survey. *Software Testing, Verification and Reliability* 22(2), 2012, pp. 67–120.
7. K. H. Rosen. *Discrete Mathematics and Its Applications*, 8th ed. McGraw-Hill, 2019.

## License

MIT. See [LICENSE](LICENSE).
