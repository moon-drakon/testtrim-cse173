# Architecture

TestTrim is a single Maven module with seven packages. The solvers do not depend on the GUI or the CLI, so both front ends call the same code.

## Packages

| Package | Classes | Role |
|---|---|---|
| `testtrim.model` | `CoverageModel`, `NaturalOrder`, `DatasetException` | Immutable relation R ⊆ T × U, bit masks, validation, ID ordering |
| `testtrim.io` | `CsvLoader`, `CsvWriter`, `SampleDatasets` | CSV parsing with line numbers, export, bundled samples |
| `testtrim.algorithms` | `GreedyCoverSolver`, `ExactSetCoverSolver`, `CoverAnalysis`, `ExhaustiveStudy`, `CoverSolution`, `LowerBound`, `CountingBound`, `DisjointSupportBound`, `MaxBound`, `BoundComparison` | Solvers, bounds, explanations, exhaustive experiments |
| `testtrim.verification` | `CoverageVerifier`, `BoundWitnessValidator` | Feasibility and witness checks with `java.util.Set` only |
| `testtrim.lab` | `TestingLab`, `Workspace`, `JUnitRunner`, `LineCoverage`, `MeasuredMatrix`, `ExampleProject`, `LabTools`, `LabException` | Compile, run and measure a real JUnit suite |
| `testtrim.cli` | `CommandLineApp`, `LabCommand` | `solve`, `verify`, `research`, `benchmark`, `bounds`, `lab`, `samples` |
| `testtrim.ui` | `MainFrame`, eight pages, `AppState`, `Analysis`, `DatasetDraft`, components | Swing desktop app |

`testtrim.Main` starts the GUI when there are no arguments and a display is present. Otherwise it runs the CLI.

## Data flow

```mermaid
flowchart LR
    CSV[CSV file or bundled sample] --> L[CsvLoader]
    ED[Matrix and dataset editor] --> D[DatasetDraft]
    L --> M[CoverageModel<br/>sets + 64-bit masks]
    D --> M
    M --> G[GreedyCoverSolver]
    M --> E[ExactSetCoverSolver]
    M --> A[CoverAnalysis]
    G --> V[CoverageVerifier<br/>Set operations only]
    E --> V
    M -. coverageRelation as sets .-> V
    G --> OUT[GUI pages and CLI output]
    E --> OUT
    A --> OUT
    V --> OUT
```

## Greedy flow

```mermaid
flowchart TD
    S([start]) --> T["target = U ∩ ⋃ C(t)"]
    T --> Q{"covered = target?"}
    Q -- yes --> R([return suite and steps])
    Q -- no --> P["gain(t) = |C(t) ∖ covered| for every test"]
    P --> B["pick the largest gain; ties go to the first ID in natural order"]
    B --> U["record the step; covered = covered ∪ C(t)"]
    U --> Q
```

## Exact flow

```mermaid
flowchart TD
    S([start]) --> LB["k = ⌈|target| / max |C(t)|⌉"]
    LB --> K{"k ≤ n?"}
    K -- no --> X(["unreachable: T covers the target"])
    K -- yes --> C[next k-subset in lexicographic order]
    C --> PR{"can this branch still cover the target?"}
    PR -- no --> SKIP[prune branch] --> C
    PR -- yes --> F{"union = target?"}
    F -- yes --> R(["return subset: minimum, lexicographically first"])
    F -- no --> MORE{more k-subsets?}
    MORE -- yes --> C
    MORE -- no --> INC["k = k + 1"] --> K
```

## Testing Lab pipeline

```mermaid
flowchart TD
    A[Extract example sources] --> B[javac --release 21, main then tests]
    B --> C[SHA-256 fingerprint of build/classes]
    C --> D[Full suite: one JVM, JaCoCo agent]
    D -->|failure or unexpected skip or abort| X[Block optimisation and show outcomes]
    D --> E[Each passing test alone: one JVM each, up to 4 in parallel]
    E --> F{Union of per-test lines = full-suite lines?}
    F -->|no| Y[INCONSISTENT_COVERAGE]
    F -->|yes| G[Merge lines with equal coverers into blocks]
    G --> H[Greedy and exact on the block model]
    H --> I[Line-level check with CoverageVerifier]
    I --> J[Rerun each reduced suite with JaCoCo]
    J --> K{Lines = baseline and all passed?}
    K --> L[Run full and reduced suites on the defect variant]
```

The fingerprint is checked again before every JVM run. JaCoCo also reports execution data whose class IDs do not match the analysed class files; TestTrim treats that as `CLASS_MISMATCH`. Each run uses a fresh attempt directory and has a 90-second timeout. On timeout or cancellation, the runner stops the child JVM and attempts to stop its descendants. The Testing Lab waits for cleanup before enabling a new run.

Tools come from Maven: `maven-dependency-plugin` copies the JaCoCo agent and the JUnit Platform Console Standalone jar to `target/lib/tools`. `LabTools.locate()` looks there, next to the running jar, or in the `testtrim.tools` system property.

## Design decisions

**Bit masks for the solvers, sets for the verifier.** Masks make a union one OR and a count one `bitCount`. The verifier reads `CoverageModel.coverageRelation()`, which holds plain sets, so a bug in mask construction or mask logic shows up as a disagreement.

**Immutable model.** `CoverageModel` cannot change after construction. Editing in the GUI goes through `DatasetDraft`, which validates each edit and builds a new model. A rejected edit leaves the previous dataset in place.

**Validation in two places.** `CsvLoader` checks the file and reports line numbers. `CoverageModel.of` checks the same rules for any caller, including the GUI editor. Duplicate IDs, unknown requirements and the size limits are rejected in both.

**Natural ID order.** Tests are sorted with `NaturalOrder` (T2 before T10). Both tie rules depend on this order, and it does not depend on row order in the CSV.

**Infeasible inputs still produce suites.** Both solvers cover the coverable part and set `feasible = false` with the uncoverable requirements. The GUI and CLI identify the partial search target and report that the declared universe is infeasible. The verifier rejects such suites, which is correct.

**Two exact strategies.** `PLAIN` is the textbook enumeration used in the proof. `PRUNED` is the default. Tests assert that plain and pruned select the same subset on all 3 × 4 and 4 × 4 matrices and on seeded random instances. The 3 × 5 matrix sweep compares pruned optimum size with BFS.

**No external UI library.** The dark theme is a custom `MetalTheme` plus a few painted components (`Card`, `FlatButton`, `Segmented`, `Chip`, `CountBars`, `CoverageStrip`). The packaged app needs the JDK and the adjacent `lib/` directory. File dialogs use `java.awt.FileDialog`, which shows the native dialog.

**Fonts.** Segoe UI has no glyphs for ⊆, ∀ or ∃. On Windows, plain text uses Segoe UI Symbol, which has the same Latin glyphs plus the math symbols. Other platforms fall back to Inter, Helvetica Neue, Noto Sans or the Java logical font.

**Blocks instead of lines.** The checkout suite covers 80 lines, more than one 64-bit mask holds. Lines with the same covering-test set form an equivalence class. A subset covers every line exactly when it covers one line of each class, so the block model has the same covers and the same minimum. The line-level verifier checks the result against the 80 original lines, so the merge is checked too.

**Child JVMs, not an in-process launcher.** A fresh JVM per test isolates static state and gives each run its own execution-data file. It costs about two seconds of start-up per run. TestTrim runs up to four of them in parallel; the IDs and the matrix do not depend on the order in which they finish.

**Extra bounds through one interface.** `ExactSetCoverSolver` accepts an optional `LowerBound`. It raises the starting level at the root and cuts a branch when the bound for the missing requirements exceeds the free slots. The Research Lab and `bounds` command compare the baseline with the counting/disjoint-support combination. The ordinary solver uses counting pruning.

**Timing.** The GUI reports the median of five runs after one warm-up run. `testtrim benchmark` uses five warm-up runs and 21 timed runs by default. Single cold runs include JIT compilation and class loading, so they are not reported.

## GUI pages

| Page | Shows |
|---|---|
| Dashboard | Counts, result headline, bars, reasons behind the numbers, verification status |
| Dataset Manager | Samples, open/save CSV, new dataset, add/rename/remove IDs, CSV preview |
| Coverage Matrix | Editable Boolean matrix, per-column coverer counts, greedy/exact highlight |
| Algorithm Comparison | Greedy steps with a step-through strip, exact search levels, plain vs pruned effort |
| Mathematical Analysis | Generated text: model, power set counts, inclusion-minimality, optimality proof |
| Verification | Greedy, exact or custom suite; witnesses per requirement; missing and unknown IDs |
| Testing Lab | Workflow status, test outcomes, measured matrix and CSV export, reduction and reruns, fault check, timing |
| Research Lab | Exhaustive greedy-versus-exact study, lower-bound comparison |

The sidebar groups the pages into the Mathematics Lab (1 to 6), the Real Testing Lab (7) and the Algorithm Research Lab (8). Ctrl+1 to Ctrl+8 switch pages. Focus outlines identify keyboard targets. Arrow keys change options or move the matrix cursor. Space toggles a custom-suite chip or a matrix cell. The window fits the work area and scrolls the layout on smaller logical displays. `AppState` stores a mode, declared or measured, and an unsaved flag. Loading, opening, starting a new dataset or closing the window asks first when there are unsaved edits. Editing a measured matrix turns it into a declared one, because it no longer matches a measurement.

The lab pages run their work in `SwingWorker`s and update the page through `publish`, so the event thread never waits for a test process.

All pages listen to `AppState`. Any edit or load recomputes one `Analysis` record, and every page redraws from it.
