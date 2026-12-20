# Task S1: disjoint-support lower bound

Owner: Shibli Rahman Moon. The supplied ChatGPT-assisted implementation is integrated and passed final local release verification on both JDKs. Personal attribution, explanation and review remain member responsibilities.

## Goal

Review `DisjointSupportBound.compute` in `src/main/java/testtrim/algorithms/DisjointSupportBound.java`. The enhanced exact solver uses max(counting bound, disjoint-support bound) to skip levels and cut branches. Measure the effect with the same work metric as the baseline.

## Definitions

- The **support** of a requirement r is sup(r) = { t ∈ T : r ∈ C(t) }.
- A set W ⊆ U is a **disjoint-support packing** if sup(r) ∩ sup(r′) = ∅ for all distinct r, r′ ∈ W.

## Theorem

If W is a disjoint-support packing, every cover S has |S| ≥ |W|.

*Proof.* S is a cover, so for each r ∈ W some test f(r) ∈ S covers r, and f(r) ∈ sup(r). Suppose f(r) = f(r′) for distinct r, r′ ∈ W. Then that test lies in sup(r) ∩ sup(r′), which is empty. Contradiction. So f : W → S is injective, and |S| ≥ |W|. ∎

Consequences:

1. Any packing gives a valid bound. You do not need the largest one.
2. The maximum of two valid bounds is valid, so max(counting, packing) never exceeds the minimum.
3. A valid bound never changes the subset exact search returns. It only removes levels and branches that contain no cover.

This is weak duality between covering and packing. Finding a maximum packing is itself NP-hard in general (it is a maximum independent set in the conflict graph of requirements), so use a heuristic.

## Interface

```java
public interface LowerBound {
    record Bound(int value, long witness) { }
    String name();
    Bound compute(long[] masks, int from, long target);
}
```

- Use only `masks[from]`, `masks[from + 1]`, … The solver calls this at the root with `from = 0` and at search nodes with `from = i + 1` and `target` = the requirements still missing.
- The caller guarantees that the union of `masks[from..]` contains `target`.
- Return `Bound(k, witness)`: `witness` has exactly k bits, all inside `target`, and no mask in `masks[from..]` has two of them.
- For `target == 0` return `Bound(0, 0L)`.
- Do not modify `masks`. Use a fixed order, so the same input always gives the same witness.
- The solver checks suffix feasibility before it calls the bound. `ExtraBoundContractTest` checks that it never passes a target the suffix cannot cover. If a target bit still has an empty support, leave it out of the witness: the validator rejects a witness requirement that no test covers.

## Suggested approach

1. For each requirement bit r in `target`, build its support as an `int` bit set over the tests `from … n−1`. There are at most 18 tests, so an `int` is enough.
2. Order requirements by support size, smallest first. Smaller supports are a heuristic. Break equal support sizes by ascending requirement bit index.
3. Go through them in that order. Keep r when its support shares no test with the supports already kept.
4. Return the kept bits as the witness.

Cost: O(m · n) to build supports, O(m log m) to sort, O(m) to pack. Each call is cheap, but the solver calls it at every surviving node. Measure whether the saved nodes outweigh that cost. Do not assume it.

### Implementation walkthrough

1. Handle the empty target first. Check the interface guarantee: the remaining tests already cover every target bit. The solver detects an impossible suffix before calling the bound.
2. On paper, draw a table with one row per set bit in the target. For each row, scan test indices from `from` to the end and mark tests that cover that bit. Keep the requirement bit and its support together.
3. Sort those rows by support size and then by requirement bit index. Start with an empty witness and an empty record of test indices already used by earlier supports.
4. Walk the rows once. Check whether the candidate support intersects the used test indices. If the intersection is empty, add the original requirement bit to the witness and add its entire support to the used indices.
5. Count witness bits for the value. Trace both examples by hand, then check that the witness is inside the target and each available test covers at most one witness requirement. Keep the input masks unchanged.

**Suffix example.** Let `T1={R1,R2}`, `T2={R1,R3}`, `T3={R2}`. At `from=1` and target `{R1,R2}`, supports are `{T2}` and `{T3}`. Both can be kept, so the bound is 2. At the root with the same target, both supports contain T1 and the packing has size 1. R3 is outside the partial target in both calls.

## Worked example 1: demonstration dataset

| r | sup(r) |
|---|---|
| R1, R2, R3 | {T1, T3} |
| R4, R5 | {T2, T3} |
| R6, R7, R8 | {T1, T4} |
| R9 | {T2, T4} |
| R10 | {T4} |

Smallest support first: R10 {T4}. Next R1 {T1, T3}: disjoint from {T4}, keep. R4 {T2, T3} shares T3. R6 {T1, T4} shares both. R9 {T2, T4} shares T4. Packing W = {R10, R1}, bound 2. The counting bound is also ⌈10 / 6⌉ = 2. Minimum is 2.

## Worked example 2: packing beats counting

| Test | Covers |
|---|---|
| T1 | R1 R2 R3 R4 R5 R6 |
| T2 | R7 |
| T3 | R8 |
| T4 | R1 R7 |

Counting: ⌈8 / 6⌉ = 2. Supports: R2…R6 → {T1}, R8 → {T3}, R1 → {T1, T4}, R7 → {T2, T4}. Packing: R2, then R8, skip R1 (T1), keep R7. W = {R2, R8, R7}, bound 3. The minimum is 3 ({T1, T2, T3} or {T1, T3, T4}). The counting bound alone would start at level 2 and search it in vain.

## Independent validation

`testtrim.verification.BoundWitnessValidator` checks a witness with plain sets: each witness requirement has a coverer, no test covers two of them, and the value equals the witness size. Use it in your own tests and in the viva.

## Acceptance tests

The six original acceptance tests run in the normal Maven suite. Use `sh ./mvnw -Dtest=DisjointSupportBoundTest test` for a focused run. They check:

1. empty target gives `Bound(0, 0)`;
2. demo dataset gives 2 with a valid witness;
3. example 2 gives 3 while counting gives 2;
4. on every feasible 4 × 4 matrix the bound never exceeds the independent BFS minimum and the witness is valid;
5. on 3,000 random suffix and partial-target cases the bound never exceeds the brute-force minimum, and the witness obeys the contract;
6. with max(counting, packing) the exact search returns the same subset as the baseline on every feasible 4 × 4 matrix and every sample, and never visits more nodes.

The release tests also check the 96,663 valid suffix/target states of all 3 × 4 matrices and the high bits of the supported model.

## Measuring the effect

```
./mvnw -q package -DskipTests
java -jar target/testtrim.jar bounds 7
```

It prints, per sample and per exhaustive shape: minimum, root bounds, nodes, pruned branches, equal-subset counts and paired median times. Report:

- how often the root bound got tighter;
- total nodes before and after;
- solver time before and after with the same in-process workload and warm-up policy, separately from node counts. The current `testtrim benchmark` measures the counting baseline and plain enumeration.

Nodes can only go down with a valid bound. Time can go up, because each node now computes the bound. Report what you measure.

## Done when

- [ ] `compute` implemented and committed by you
- [x] All six acceptance tests enabled and passing (2026-12-20)
- [ ] Personal review and independent demonstration of determinism and unchanged input masks
- [x] Clean Wrapper verification passes on JDK 21 and 25 (2026-12-20)
- [x] Paired counts and timings recorded in the [release evidence](../RELEASE-VERIFICATION.md#s1-and-exhaustive-research) (2026-12-20)
- [ ] proof and both worked examples explained in your own words in `docs/MATHEMATICS.md`

## Viva questions

1. Why does every disjoint-support packing give a valid bound?
2. Why do you combine the counting bound and the packing bound with a maximum and not a sum?
3. Why not compute the largest packing?
4. Why can a valid bound never change the subset exact search returns?
5. Nodes go down. Why can the time still go up?
6. What happens if the support also counts tests before `from`?
