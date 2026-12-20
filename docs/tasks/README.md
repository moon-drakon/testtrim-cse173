# Member tasks

Each task has an assigned owner. Technical verification and evidence are tracked separately from a member’s personal implementation, review or sign-off. Link genuine contribution evidence when available and record any required assistance disclosure.

| Task | Owner | Area | Status |
|---|---|---|---|
| [S1](S1-disjoint-support-bound.md) | Shibli Rahman Moon | Disjoint-support lower bound | Integrated and verified. Personal sign-off pending. |
| V1 | Tazrian Islam Tasin | Second defect variant and fault table | Deferred by the feature freeze |
| V2 | Tazrian Islam Tasin | Witness validation, residual-state tests and review of S1 | Independent technical evidence recorded. Personal review pending. |
| V3 | Tazrian Islam Tasin | Reproducibility audit on JDK 21 and 25 | Local technical evidence recorded. Member review and hosted CI pending. |
| A1 | Mohammad Hamim | Measured-matrix CSV export in the Testing Lab | Implemented. The export and reload integration test passed on both JDKs. |
| A2 | Mohammad Hamim | Keyboard-only and display-scaling review | Swing actions and forced Windows scaling verified. Manual native and cross-OS pass pending. |
| A3 | Mohammad Hamim | Demo preparation and 60-second video | Pending team recording and rehearsal. |

## Feature freeze

After S1, V2, A1 and A2 pass, the feature set is frozen. Only fixes for correctness, readability, usability and integration go in after that. PIT, weighted set cover, external projects, databases, cloud services and new GUI pages stay out.

## Completion criteria

These criteria cover the technical checks and handover to each member. See the release verification record for observed results.

**Shibli Rahman Moon (S1)**

- Verify the supplied S1 implementation, with no `@Disabled` left in `DisjointSupportBoundTest`. Shibli records his own contribution and assistance.
- All six acceptance tests pass. Independent regression coverage includes repeat determinism and unchanged input masks.
- `./mvnw verify` passes.
- `testtrim bounds` output (nodes, pruned branches, median times) recorded in `docs/TESTING.md`, with the JDK version.
- Proof, both worked examples and the max-not-sum argument in Shibli's own words in `docs/MATHEMATICS.md` section 10.
- Shibli can answer the viva questions in `S1-disjoint-support-bound.md` without notes.

**Tazrian Islam Tasin (V2, V3)**

- Independently review the residual-state test: for every 3 × 4 matrix, every `from` and every target inside the union of `masks[from..]`, the bound is at most the brute-force minimum and the witness obeys the contract for that suffix.
- Personally check three witnesses with `BoundWitnessValidator` and record the matrix and reasoning.
- Review findings for S1 written down, including any problem found.
- Clean `./mvnw verify` on JDK 21 and JDK 25 from a fresh copy, with test counts recorded.
- `testtrim research 3 4 3 5 4 3 4 4 4 5 5 4` and two `testtrim lab checkout --csv` runs reproduced, CSVs compared byte for byte.

**Mohammad Hamim (A1, A2, A3)**

- "Export matrix CSV" in the Testing Lab, with a test that exports, reloads with `CsvLoader` and compares.
- Keyboard-only pass over all eight pages, findings and fixes recorded.
- App checked at 100%, 150% and 200% Windows display scaling. Record any clipped text or control and fix the ones in `ui/`.
- Demo script rehearsed on a clean build; the 60-second video uses real runs only.

## V1: second defect variant

Deferred by the feature freeze. Keep it as a portfolio improvement.

Goal: show the fault-detection limit with more than one defect.

1. Add `examples/checkout-coupon-defect/files.txt` and an overlay of `DiscountPolicy.java` where SAVE10 uses `>` instead of `>=` at 100,000 paisa.
2. Add the variant to `ExampleProject.ALL`.
3. Generalise `TestingLab.faultCheck` callers so the CLI and the Testing Lab run every defect variant, not only `checkout-defect`.
4. Record, for each variant, whether the full, Greedy and Exact suites detect it.

Done when `TestingLabIT` has a test for the new variant, `./mvnw verify` passes, and the table is in `docs/TESTING.md` with the observed results.

## V2: witness validation, residual states and review of S1

1. Read Shibli's `DisjointSupportBound` and the proof in `docs/MATHEMATICS.md`.
2. Run `DisjointSupportBoundTest` and `testtrim bounds`. Check that `same subset` equals `instances` and `more nodes` is 0.
3. Write the residual-state test from the completion criteria. Use `BruteForceBound` as the oracle.
4. Pick three witnesses from the demo and the 4 × 4 shape. Check each one by hand with `BoundWitnessValidator`.
5. Write the findings, including any problem, in the S1 pull request.

## V3: reproducibility audit

1. Copy the repository to a new folder and run `./mvnw verify` on JDK 21 and on JDK 25.
2. Run `testtrim lab checkout --csv a.csv` twice and compare the two CSV files byte for byte.
3. Record the JDK versions, test counts and the comparison in `docs/TESTING.md`.

## A1: CSV export in the Testing Lab

1. Add an "Export matrix CSV" button to `TestingLabPage`, enabled after step 3.
2. Write the file with `CsvWriter` through the native save dialog.
3. Add a test that exports, loads the file with `CsvLoader`, and compares it with the measured model.

## A2: keyboard-only and display-scaling review

1. Use the app without a mouse: Tab, Enter, Space, Ctrl+1 to Ctrl+8.
2. List each control that cannot be reached or operated. Fix the ones in `ui/` that you can.
3. Test the native Open and Save dialogs on Windows and on one other OS.
4. Run the app at 100%, 150% and 200% Windows display scaling. Also try `java -Dsun.java2d.uiScale=2 -jar target/testtrim.jar`.
5. Record the findings and fixes in `docs/TESTING.md`.

## A3: demo video

Record exactly 60 seconds. Show the demo dataset (greedy 3, minimum 2), then the Testing Lab run, the reduction view and the fault check. Use real runs only.
