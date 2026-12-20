# Testing

This document lists what the test suite checks and the results observed on the development machine. Every number below comes from a real run. To reproduce, run `./mvnw verify` and the CLI commands shown.

## Final technical verification

The final source passed clean Wrapper verification on both Windows JDKs: 115 unit and 19 integration passes per JDK, with zero failures, errors and skips. See the [release verification record](RELEASE-VERIFICATION.md) for current evidence. Earlier phase results below are historical.

## Reproducibility

`./mvnw clean verify` passed on both JDKs on 2026-12-20:

| JDK | Source | Unit tests | Integration tests |
|---|---|---|---|
| Microsoft OpenJDK 25.0.4 | working folder | 98 run, 6 skipped, 0 failed | 16 run, 0 failed |
| Eclipse Temurin 21.0.12 | fresh copy without `target/` | 98 run, 6 skipped, 0 failed | 16 run, 0 failed |

Both used the same local Maven cache, so this does not test a first-time dependency download.

## Phase 5 verification

Recorded on 2026-12-20 with Microsoft OpenJDK 25.0.4 on Windows.

Baseline recheck before any Phase 5 change: `.\mvnw.cmd -o clean verify` found 107 unit tests (101 passed, six S1 skips) and 19 integration passes, the same as Phase 4.

Phase 5 changed only the bound harness and its tests, not S1:

| Scope | Files |
|---|---|
| Bound harness: pruned totals, baseline-only totals, median pass time in ms | `algorithms/BoundComparison.java`, `cli/CommandLineApp.java` |
| Solver contract for extra bounds | `algorithms/ExtraBoundContractTest.java` (new) |
| Harness and CLI tests | `algorithms/LowerBoundTest.java`, `cli/CommandLineAppTest.java` |
| Acceptance test 6 no longer passes vacuously | `algorithms/DisjointSupportBoundTest.java` |

After the change, `.\mvnw.cmd -o clean verify` found 112 unit tests (106 passed, six S1 skips, zero failures or errors) and 19 integration passes. BUILD SUCCESS.

The same build reproduced the CLI evidence:

- `lab checkout`: 16 passed, one intentionally disabled, 80 of 81 executable lines covered, 34 blocks. Greedy and Exact each kept 10 of 16 tests. Both reruns passed 10 of 10 and covered exactly the 80 baseline lines. Both reduced suites missed the controlled defect that the original suite detects.
- `lab checkout-defect`: exit 4. Only `DeliveryCalculatorTest.deliveryIsFreeFromExactlyTwoThousandTaka` failed (expected 0, got 6000), and optimisation was blocked.
- `research 3 4 3 5 4 3 4 4 4 5 5 4`: 2,203,648 matrices, greedy worse than exact on 38,616, the same counts as below.

Keeping all 80 baseline lines means the reduced suites keep 100% of what the full suite covers. It does not mean 100% coverage of the application: line `DeliveryCalculator.java:10` is not covered by any test.

The S1 enhanced comparison was still open at this checkpoint. See [Lower-bound comparison](#lower-bound-comparison).

## Phase 4 verification

The final source snapshot passed `.\mvnw.cmd -B clean verify` on Windows with Microsoft OpenJDK 25.0.4 in 6 min 18 s. Surefire discovered 107 tests: 101 passed and the six S1 tests stayed disabled. All 19 Failsafe tests passed, including both real Swing workflows, with zero integration failures, errors or skips. The final workspace build on Temurin 21.0.12 also discovered 107 unit tests and recorded 101 passes and six skips. Its earlier Phase 4 clean run passed the same 19 integration tests, before the last two validation regressions were added.

The six-shape CLI study reproduced 2,203,648 matrices and the recorded counts below. The three BFS comparison shapes still contribute 102,400 matrix checks. The Windows Git Bash wrapper command and both CI smoke commands were checked locally. The hosted GitHub Actions matrix (Ubuntu and Windows, JDK 21 and 25) passed 115 unit and 19 integration tests in each job ([run](https://github.com/moon-drakon/testtrim-cse173/actions/runs/50601722343)).

### Reproduce the checkout evidence

Build with `sh ./mvnw -B clean verify` (macOS/Linux) or `.\mvnw.cmd -B clean verify` (Windows PowerShell), then use the same JDK to run:

```text
java -jar target/testtrim.jar lab checkout --work target/checkout-evidence --csv target/checkout-matrix.csv
java -jar target/testtrim.jar lab checkout-defect --work target/defect-evidence
java -Xmx512m -jar target/testtrim.jar research 3 4 3 5 4 3 4 4 4 5 5 4
```

Each JUnit launch writes to a fresh attempt directory. The run checks the exact selected identities and reports the known disabled gift-card test separately from unexpected skips and aborts. The defective baseline blocks optimisation with exit 4. The injected failure is `DeliveryCalculatorTest.deliveryIsFreeFromExactlyTwoThousandTaka` (expected 0, got 6000). Both reduced suites pass the healthy rerun and miss this specific defect.

| Windows JDK used to compile and run checkout | Covered / executable lines | Blocks | Greedy / exact tests | Passing reduced reruns |
|---|---:|---:|---:|---|
| Temurin 21.0.12 | 80 / 81 | 33 | 10 / 10 | 10/10 each, same 80 line IDs |
| Microsoft OpenJDK 25.0.4 | 80 / 81 | 34 | 10 / 10 | 10/10 each, same 80 line IDs |

Both healthy original suites had 16 passes and one intentionally disabled test. Each selected suite kept 10 of the 16 passing tests, a 37.5% reduction. Independent enumeration of both exported matrices found the same unique minimum: `T02, T03, T04, T05, T06, T07, T08, T11, T14, T15`. The integration test also checks all 65,536 subsets of the 16 passing tests against the original line relation and its compressed representation.

The supplied Linux/JDK 21 result had 33 blocks. That count was reproduced on Windows without changing the checkout sources. Across the two local runs, the only difference in the per-line support sets was `DeliveryCalculator.java:14`. Temurin 21 attributed it to two additional methods, `CheckoutTest.fullCheckoutWithBulkCouponAndFreeDelivery` (T07) and `DeliveryCalculatorTest.deliveryIsFreeFromExactlyTwoThousandTaka` (T10). The only differing application class file was `DeliveryCalculator.class`. The compiled instructions agreed and `javap -l` showed a JDK 25 line-table entry assigning bytecode offset 67 to line 12 in the switch expression. A controlled replay kept the runtime on JDK 21 and ran T07 and T10 against each set of compiled application classes. The line was covered with the JDK 21 class and uncovered with the JDK 25 class. This isolates the observed attribution difference to the compiled input. Compare matrices only within a recorded toolchain, and record the application class fingerprint with coverage evidence.

### Phase 4 change map

| Scope | Files |
|---|---|
| Coverage semantics and research limits | `algorithms/{CoverAnalysis,ExhaustiveStudy,BoundComparison}.java`, `cli/CommandLineApp.java`, `ui/{Analysis,AnalysisPage,ComparisonPage,DashboardPage,ResearchLabPage}.java` |
| CSV round-trip contract | `model/CoverageModel.java`, `io/CsvLoader.java` |
| Real execution, outcomes and cancellation | `cli/LabCommand.java`, `lab/{ExampleProject,JUnitRunner,TestOutcome,TestingLab,Workspace}.java`, `ui/{MainFrame,TestingLabPage,Theme}.java` |
| S1 witness contract | `verification/BoundWitnessValidator.java`, `docs/tasks/S1-disjoint-support-bound.md` |
| Regression tests | `algorithms/{CoverAnalysisTest,LowerBoundTest}.java`, `cli/CommandLineAppTest.java`, `lab/{MeasuredMatrixTest,TestingLabIT}.java`, `ui/GuiIntegrationTest.java` |
| Reproducibility and scope | `README.md`, `docs/{ARCHITECTURE,MATHEMATICS,TESTING}.md` |

Production Java files are under `src/main/java/testtrim/`. Tests are under `src/test/java/testtrim/`. The academic report and slide deck remain draft artifacts.

## Environment of the recorded run

- Windows 11 Pro 10.0.26100, Intel Core i3-7130U (2.70 GHz), 8 GB RAM
- Microsoft OpenJDK 25.0.4, Maven 3.9.11 through the Maven Wrapper, JUnit 5.13.4, JaCoCo 0.8.16
- Bytecode target: Java 21 (`maven.compiler.release=21`)
- Recorded on 2026-12-20

## Result

`./mvnw clean verify` runs two phases. Surefire runs the unit tests. Failsafe runs the `*IT` classes, which start real JVMs.

```
Unit tests (Surefire):        Tests run: 115, Failures: 0, Errors: 0, Skipped: 0
Integration tests (Failsafe): Tests run: 19, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

This is the final run on both JDKs. Before S1 was completed, the same build had 112 unit tests with six S1 skips.

The first build of this project had 79 unit tests. All 79 still pass unchanged.

| Test class | Tests | Covers |
|---|---:|---|
| `AcceptanceTest` | 5 | The five mandatory acceptance tests |
| `NaturalOrderTest` | 5 | T2 < T10, leading zeros, total-order properties on 60 random IDs |
| `CoverageModelTest` | 5 | Masks match the relation, sorting, 60-bit universe, invalid input |
| `CsvLoaderTest` | 17 | Comments, BOM, trailing cells, ten malformed-input cases with line numbers, limits, round trip, all samples |
| `GreedyCoverSolverTest` | 5 | Demo steps, tie rule, redundant suite, infeasible input, invariants on 2,000 random instances |
| `ExactSetCoverSolverTest` | 10 | Level-by-level search effort, counting bound, binomials, tie rule, maximum input, empty inputs, 500 random instances |
| `CoverAnalysisTest` | 6 | Unique contributions, necessary tests, power-set counts, overlaps |
| `CoverageVerifierTest` | 6 | Witnesses, unknown and duplicate IDs, vacuous truth on U = ∅, relation outside T × U |
| `ExhaustiveValidationTest` | 3 | Every Boolean matrix of three shapes against the BFS oracle |
| `CommandLineAppTest` | 14 | `solve`, `verify`, `research`, `benchmark`, `bounds`, exit codes, error messages |
| `GuiIntegrationTest` | 15 | Page refresh, cell edits, rejected edits, renames, limits, mouse clicks, unsaved flag, declared and measured mode, lab pages build headless |
| `LowerBoundTest` | 7 | Counting bound equals the solver formula, max of bounds, an extra valid bound keeps the subset and never adds nodes, unavailable bound, harness timing and pruned totals, witness validator |
| `ExtraBoundContractTest` | 2 | The solver asks an extra bound only about coverable residual targets; a zero bound changes no subset, node or pruned count |
| `DisjointSupportBoundTest` | 8 | Six S1 acceptance tests, every 3 × 4 residual state against an independent oracle (96,663 states), stable witness order |
| `MeasuredMatrixTest` | 7 | Block merging, block minimum equals line minimum, inconsistent union, more than 18 tests, JUnit XML parsing |

Integration tests, real JVMs:

| Test class | Tests | Covers |
|---|---:|---|
| `TestingLabIT` | 16 | Outcomes 16/0/1, uncovered line text, every matrix line executable, union equals baseline, reduction, reruns preserve the baseline, fault check, second collection gives the same CSV and fingerprint, tampered class file, execution data from other classes, missing data, timeout, unknown test selector |
| `DefectiveSuiteIT` | 1 | The defect variant fails exactly `deliveryIsFreeFromExactlyTwoThousandTaka` and optimisation is refused |
| `TestingLabPageIT` | 2 | The Testing Lab page runs the workflow in a `SwingWorker` and fills every view; the defect variant shows the blocked banner |

## Acceptance tests

| # | Scenario | Expected | Observed |
|---|---|---|---|
| A1 | Demo dataset | Greedy {T1, T2, T4} with gains 6, 3, 1; exact {T3, T4}; both 10/10 | Pass |
| A2 | Empty universe | Exact optimum 0, no error | Pass |
| A3 | Demo plus uncoverable R11 | INFEASIBLE, witness R11 | Pass |
| A4 | T10 and T2 with identical coverage | One test, T2, by natural order | Pass |
| A5 | Tampered suite {T3} | Rejected, missing R6, R7, R8, R9, R10, coverage 5/10 | Pass |

## Exhaustive validation

`ExhaustiveValidationTest` builds every Boolean matrix of a given shape. For each matrix it checks:

1. exact size = BFS oracle size;
2. plain and pruned search return the same subset (3 × 4 and 4 × 4);
3. the verifier accepts both suites exactly when the dataset is feasible;
4. greedy covers the same requirements as exact and is never smaller.

Observed output of `./mvnw verify`:

```
[exhaustive] |U|=3 |T|=4 matrices=4096 feasible=3375 greedy>exact=0 (without any tie: 0) greedy-not-inclusion-minimal=0
[exhaustive] |U|=3 |T|=5 matrices=32768 feasible=29791 greedy>exact=0 (without any tie: 0) greedy-not-inclusion-minimal=0
[exhaustive] |U|=4 |T|=4 matrices=65536 feasible=50625 greedy>exact=768 (without any tie: 0) greedy-not-inclusion-minimal=576
```

The feasible counts match the formula (2^n − 1)^m: a matrix is feasible exactly when every requirement column has at least one 1. For 3 × 4 that is 15^3 = 3,375.

## Greedy versus exact on larger shapes

Command: `java -jar target/testtrim.jar research 3 4 3 5 4 3 4 4 4 5 5 4`

| \|U\| | \|T\| | Matrices | Feasible | Greedy > exact | Share | Without any tie | Greedy not inclusion-minimal | Worst gap | Time |
|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 3 | 4 | 4,096 | 3,375 | 0 | 0.0% | 0 | 0 | 0 | 201 ms |
| 3 | 5 | 32,768 | 29,791 | 0 | 0.0% | 0 | 0 | 0 | 680 ms |
| 4 | 3 | 4,096 | 2,401 | 24 | 1.0% | 0 | 24 | 1 | 59 ms |
| 4 | 4 | 65,536 | 50,625 | 768 | 1.5% | 0 | 576 | 1 | 755 ms |
| 4 | 5 | 1,048,576 | 923,521 | 15,384 | 1.7% | 0 | 9,000 | 1 | 6.03 s |
| 5 | 4 | 1,048,576 | 759,375 | 22,440 | 3.0% | 0 | 16,620 | 1 | 5.43 s |

Rerun after Phase 3 on the same machine: every count is identical. Times were 263 ms, 776 ms, 71 ms, 648 ms, 5.67 s and 4.29 s.

Findings:

- With three requirements greedy never loses. [MATHEMATICS.md](MATHEMATICS.md) section 8 proves this, so the 4,096-matrix check validates the exact solver but cannot show the greedy weakness.
- The first loss appears at four requirements and three tests: T1 = {R1, R3}, T2 = {R3, R4}, T3 = {R1, R2}. It is shipped as `greedy-redundant.csv`.
- In every shape above, every greedy loss involves a tie in at least one step. The shipped demo and the eight-requirement example in [MATHEMATICS.md](MATHEMATICS.md) show tie-free losses outside these shapes.
- Greedy is off by one test at most in these shapes.

## Real Testing Lab

Command: `java -jar target/testtrim.jar lab checkout --csv matrix.csv --timing 5`

The bundled project has 8 source classes (10 class files) and 17 JUnit tests. One test is `@Disabled`.

### Original suite

| Result | Count |
|---|---:|
| Discovered | 17 |
| Passed | 16 |
| Failed or error | 0 |
| Skipped | 1 (`giftCardReducesPayable`, disabled) |

JaCoCo reports 81 executable lines. The full suite covers 80. The uncovered line is `DeliveryCalculator.java:10`, the `throw` for a missing delivery zone. It is listed as uncovered and left out of the target.

### Measured matrix

Historical Microsoft OpenJDK 25.0.4 run: 16 passing tests × 80 lines, merged into 34 blocks. Lines per test, each measured in its own JVM:

| ID | Test | Lines |
|---|---|---:|
| T01 | `CartTest.addsQuantitiesForTheSameProduct` | 26 |
| T02 | `CartTest.rejectsMoreThanFiftyUnitsOfOneProduct` | 16 |
| T03 | `CartTest.rejectsProductsWithoutPrice` | 5 |
| T04 | `CartTest.rejectsZeroQuantity` | 9 |
| T05 | `CartTest.removesALineAndRejectsUnknownProducts` | 17 |
| T06 | `CheckoutTest.emptyCartIsRejected` | 13 |
| T07 | `CheckoutTest.fullCheckoutWithBulkCouponAndFreeDelivery` | 58 |
| T08 | `CheckoutTest.receiptShowsAmountsInTaka` | 12 |
| T09 | `CheckoutTest.smallOrderOutsideDhakaPaysDelivery` | 53 |
| T10 | `DeliveryCalculatorTest.deliveryIsFreeFromExactlyTwoThousandTaka` | 11 |
| T11 | `DeliveryCalculatorTest.expressIsOnlyAvailableInDhaka` | 14 |
| T12 | `DeliveryCalculatorTest.standardChargeDependsOnZone` | 11 |
| T13 | `DiscountPolicyTest.bulkDiscountOnTenUnitsOfOneProduct` | 29 |
| T14 | `DiscountPolicyTest.couponsBelowTheirMinimumGiveNothing` | 30 |
| T15 | `DiscountPolicyTest.rejectsUnknownCoupons` | 27 |
| T16 | `DiscountPolicyTest.save10GivesTenPercentAboveTheMinimum` | 30 |

Example blocks:

| Block | Covered by | Lines |
|---|---|---|
| B05 | T04 | `Cart.java` 23 |
| B20 | T07, T10 | `DeliveryCalculator.java` 17 |
| B21 | T11 | `DeliveryCalculator.java` 20, 21, 23 |
| B30 | T08 | `Money.java` 11; `Receipt.java` 6, 8 to 11 |
| B34 | T06, T07, T09, T10, T11, T12 | `Zone.java` 3 to 5 |

Two collections, one sequential and one with four parallel JVMs, produced byte-identical CSV files.

### Reduction and reruns

| Suite | Tests | Selected | Rerun | Lines | Missing | Extra | Baseline |
|---|---:|---|---|---:|---:|---:|---|
| Original | 16 | all passing tests | 16 passed | 80 | 0 | 0 | |
| Greedy | 10 | T07, T02, T11, T03, T04, T05, T06, T08, T14, T15 | 10 passed | 80 | 0 | 0 | preserved |
| Exact | 10 | T02, T03, T04, T05, T06, T07, T08, T11, T14, T15 | 10 passed | 80 | 0 | 0 | preserved |

Greedy reaches the minimum here, and its suite is inclusion-minimal. Both suites pass the line-level verifier against the 80 original lines, and both reruns reproduce exactly the baseline lines.

Solver time for one run on the 16 × 34 block model was between 0.1 ms and 2 ms across five runs, for both solvers. These are single cold runs; use `testtrim benchmark` for medians.

### Fault check

`checkout-defect` changes one comparison in `DeliveryCalculator`: free delivery uses `>` instead of `>=` at 2,000 Tk.

| Suite | Tests | Against the defect | Failing test |
|---|---:|---|---|
| Original | 16 | detects | `deliveryIsFreeFromExactlyTwoThousandTaka`: expected 0, was 6000 |
| Greedy | 10 | misses | none |
| Exact | 10 | misses | none |

T10 is the only test that checks the exact boundary. Every line T10 executes is also executed by another selected test, mostly T07, so neither solver needs T10. The reduced suites keep all 80 lines and lose the only check that fails on this defect. Equal line coverage does not mean equal fault detection.

`lab checkout-defect` runs the same original suite on the defective code: 15 passed, 1 failed, 1 skipped. TestTrim prints the failure and stops with exit code 4 before measuring coverage.

### Test execution time

Wall time per JVM run without the coverage agent, median of 5, including JVM start-up:

| Suite | Median |
|---|---:|
| Original, 16 tests | 2,060.15 ms |
| Exact, 10 tests | 1,915.16 ms |

The saving is small because JVM start-up and JUnit discovery take most of the two seconds. The test bodies themselves are short. Solver time is reported separately above and is three orders of magnitude smaller.

## Lower-bound comparison

Command: `java -jar target/testtrim.jar bounds [runs]` (default 5 runs).

It solves every instance with the baseline PRUNED search and with the same search plus max(counting, disjoint-support). It reports search nodes, pruned branches, whether the subset is the same, and the median wall time of one pass over all instances after one warm-up pass. Passes alternate their order. All times are in milliseconds.

At the pre-S1 checkpoint, only the baseline was available. The baseline was recorded on 2026-12-20 with Microsoft OpenJDK 25.0.4:

| Instances | Count | Nodes | Pruned branches | Median pass time |
|---|---:|---:|---:|---:|
| Bundled samples | 7 | 3,698 | 3,185 | 3.539 ms |
| Feasible 3 × 4 matrices | 3,375 | 9,704 | 4,307 | 9.273 ms |
| Feasible 4 × 3 matrices | 2,401 | 6,565 | 2,052 | 5.377 ms |
| Feasible 4 × 4 matrices | 50,625 | 182,778 | 82,387 | 40.015 ms |

Checks that already hold without S1:

- `LowerBoundTest` runs the harness with a brute-force bound. On every feasible 3 × 4 and 4 × 3 matrix and the small samples, it returns the same subset and never more nodes.
- `ExtraBoundContractTest` records every call the solver makes to an extra bound, over all 4,096 3 × 4 matrices (feasible and infeasible) and the samples. Every call has a target that `masks[from..]` can cover, so the bound never sees an infeasible branch. A bound that always returns 0 leaves the subset, nodes and pruned counts unchanged.
- Acceptance test 6 now fails unless the comparison is available and covers all 50,625 matrices and every sample. Before this change it passed vacuously against the stub.

A valid bound can only remove nodes. It can still make a pass slower, because each surviving node computes the bound. The [release comparison](RELEASE-VERIFICATION.md#s1-and-exhaustive-research) records both columns on this machine.

## Solver timing

Command: `java -jar target/testtrim.jar benchmark <dataset> 21` (five warm-up runs, median of 21 timed runs).

| Dataset | Tests | Requirements | Minimum | Greedy | Exact, pruned | Exact, plain |
|---|---:|---:|---:|---:|---:|---:|
| `checkout-service` | 12 | 20 | 6 | 87.1 µs | 38.9 µs (277 nodes) | 127.8 µs (2,072 subsets) |
| `max-size` | 18 | 60 | 11 | 98.4 µs | 70.7 µs (3,399 nodes) | 2.90 ms (199,383 subsets) |

At the 18-test limit, plain enumeration stays under 3 ms on this laptop. The limit is set by the 2^n growth, not by these figures: each extra test doubles the worst case.

Greedy is not faster than pruned exact search on these inputs. Both are tiny, and greedy builds a list of newly covered IDs for every step, which costs more than the mask work.

## What the tests do not show

- The Testing Lab covers one bundled project. It has not been run on an external codebase.
- One defect variant is not a fault-detection study. It shows that line coverage can be kept while a fault is missed. It does not measure how often that happens.
- Timing depends on the machine and JIT state. Treat the numbers as an order of magnitude.

## GUI checks

- `--capture` opens the real window, switches pages and saves each one as PNG. All 15 images in `docs/screenshots` come from that run, including real Testing Lab runs, and were inspected by eye. The first inspection found missing math glyphs and clipped table headers. The Phase 3 inspection found truncated lab table columns and a dashboard note that said "declared" in measured mode. All were fixed.
- `GuiIntegrationTest` sends mouse events to the matrix table and to a suite chip. The click on (T3, R10) adds the pair and both solvers rerun. The chip click updates the suite field.
- The tampered-suite screen (`07-verification-tampered.png`) shows {T3} rejected with R6 to R10 missing.
- The infeasible screen (`08-infeasible.png`) shows "Infeasible" and R11 in red.
- Not yet checked by hand: the native Open and Save dialogs. A team member should test them on each target OS.
