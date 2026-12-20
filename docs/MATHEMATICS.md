# Mathematics

This document defines the problem TestTrim solves, proves the exact solver correct, and explains why greedy can return more tests than necessary.

## 1. Model

- T is the finite set of available tests. |T| = n.
- U is the finite set of declared requirements. |U| = m.
- R ⊆ T × U is the coverage relation. (t, r) ∈ R means test t covers requirement r.
- C(t) = { r ∈ U : (t, r) ∈ R } is the set test t covers. C is a function T → P(U).

R is a finite relation, so it can be written as an n × m Boolean matrix M with M[i][j] = 1 exactly when test i covers requirement j. TestTrim stores each row as a 64-bit mask. A union of rows is then a bitwise OR, and |C(t)| is `Long.bitCount`.

Demonstration dataset (n = 4, m = 10, |R| = 19):

|    | R1 | R2 | R3 | R4 | R5 | R6 | R7 | R8 | R9 | R10 |
|----|----|----|----|----|----|----|----|----|----|-----|
| T1 | 1  | 1  | 1  | 0  | 0  | 1  | 1  | 1  | 0  | 0   |
| T2 | 0  | 0  | 0  | 1  | 1  | 0  | 0  | 0  | 1  | 0   |
| T3 | 1  | 1  | 1  | 1  | 1  | 0  | 0  | 0  | 0  | 0   |
| T4 | 0  | 0  | 0  | 0  | 0  | 1  | 1  | 1  | 1  | 1   |

## 2. Problem

A suite is a subset S ⊆ T. S is a **cover** when

    ⋃_{t ∈ S} C(t) = U

or, in predicate logic,

    ∀r ∈ U  ∃t ∈ S :  r ∈ C(t).

The **minimum set cover** problem asks for a cover of smallest cardinality |S|.

The negation tells you how a suite fails: ∃r ∈ U ∀t ∈ S : r ∉ C(t). Every such r is a **witness** of failure. The verifier reports all of them.

If ⋃_{t ∈ T} C(t) ≠ U, no subset of T is a cover. The dataset is **infeasible**, and the requirements outside the union are the witnesses. TestTrim then solves the problem for the coverable part and labels the result as infeasible.

When U = ∅, the condition ∀r ∈ ∅ (...) is vacuously true. The empty suite is a cover and the optimum is 0.

## 3. Set cover is not exact cover

Exact cover asks for chosen sets that are pairwise disjoint and whose union is U, so each requirement is covered exactly once. Set cover allows overlap. In the demo, the greedy suite {T1, T2, T4} covers R6, R7, R8 and R9 twice and is still a valid set cover. The minimum {T3, T4} happens to be disjoint, but that is a property of this dataset. TestTrim counts exact covers only as extra information.

## 4. Minimal versus minimum

- S is **inclusion-minimal** if S is a cover and no proper subset of S is a cover.
- S is **minimum** if S is a cover and no cover has fewer elements.

Every minimum cover is inclusion-minimal. The converse is false.

**Lemma 1.** A cover S is inclusion-minimal if and only if every t ∈ S covers some requirement no other member of S covers.

*Proof.* (⇐) Take a proper subset S' ⊂ S. Some t ∈ S is missing from S'. By assumption t covers some r that no other member of S covers, so r is not covered by S'. S' is not a cover. (⇒) Suppose some t ∈ S has no such requirement. Then every requirement t covers is covered by S \ {t}, so S \ {t} is still a cover. S is not inclusion-minimal. ∎

Lemma 1 turns a check over 2^|S| subsets into |S| checks. `CoverAnalysis.contributions` implements it.

**Counterexample.** In the demo, greedy returns {T1, T2, T4}. Its unique contributions are {R1, R2, R3}, {R4, R5} and {R10}. All are non-empty, so the suite is inclusion-minimal by Lemma 1. Yet {T3, T4} is a cover with two tests. Inclusion-minimal is a local property. Minimum is global.

**Why two is the minimum, by hand.** R10 is covered only by T4, so every cover contains T4. T4 covers none of R1 to R5. T3 alone covers R1 to R5; otherwise T1 and T2 are both needed. So every cover has at least two tests, and {T3, T4} has exactly two.

Counted over all 2^4 = 16 subsets (computed by `CoverAnalysis.powerSet`): five covers, one minimum cover, two inclusion-minimal covers ({T3, T4} and {T1, T2, T4}), one exact cover.

## 5. Greedy Set Cover

```
covered ← ∅; S ← ⟨⟩
while covered ≠ target:
    pick t maximising |C(t) \ covered|; ties go to the first t in natural ID order
    S ← S · t; covered ← covered ∪ C(t)
return S
```

`target` is U when the dataset is feasible, otherwise the coverable part.

**Invariant.** After k rounds, `covered` is the union of the k chosen sets, and every chosen test added at least one new requirement. By induction on k: true for k = 0; a round adds a test whose gain is the maximum gain, which is positive because some uncovered requirement of the target is covered by some test.

**Termination.** Each round adds at least one requirement, so there are at most |target| ≤ m rounds. Each test is chosen at most once because its gain drops to 0 after it is chosen.

**Gains never increase.** The uncovered set only shrinks, so the best gain in round k + 1 is at most the best gain in round k. `GreedyCoverSolverTest` checks this on 2,000 random instances.

**Cost.** Each round scans n masks with one AND and one bit count: O(n) word operations per round, O(n · min(n, m)) in total.

**Quality.** Greedy is a known approximation: |S_greedy| ≤ H(d) · |S*|, where d = max |C(t)| and H(d) = 1 + 1/2 + ... + 1/d (Johnson 1974; Chvátal 1979). For the demo, d = 6 and H(6) ≈ 2.45, so the bound allows up to 4 tests. Greedy uses 3.

**Tie rule.** Tests are sorted in natural order: embedded numbers compare by value, so T2 < T10. Plain `String.compareTo` would put T10 before T2. Natural order also makes the result independent of row order in the CSV.

## 6. Exact subset search

```
for k = 0, 1, ..., n:
    for each k-subset S of T in lexicographic order of index tuples:
        if ⋃ C(t) over S = target: return S
```

**Theorem.** The returned S is a minimum cover, and among all minimum covers it is the lexicographically first.

*Proof.* The loop over k-subsets is complete: the combination generator visits all C(n, k) tuples (i₁ < ... < i_k) in lexicographic order. Suppose the search returns S at size k, and suppose a cover S' with |S'| = j < k exists. Level j ran to completion before level k started, and it visited S'. The search would have returned S' at level j. Contradiction. So no smaller cover exists. Within level k, the generator visits tuples in lexicographic order and stops at the first cover, so S is the lexicographically first cover of size k. ∎

**Existence.** For a feasible dataset, T itself is a cover, so the loop returns by k = n at the latest. For an infeasible dataset the target is the coverable part, and T covers it.

**Counting.** Grouped by size, the search space has Σ_{k=0}^{n} C(n, k) = 2^n subsets. That is the cardinality of the power set P(T). For n = 18 that is 262,144 subsets.

### Pruned variant

`ExactSetCoverSolver.Strategy.PRUNED` walks the same lexicographic order depth-first and adds two cuts. Both only skip branches that contain no cover, so the returned subset is unchanged.

1. **Counting lower bound.** k tests cover at most k · d requirements, where d = max |C(t)|. So no cover has fewer than ⌈|target| / d⌉ tests. Levels below this bound are skipped. Demo: ⌈10 / 6⌉ = 2, so levels 0 and 1 are skipped.
2. **Branch cuts.** At a partial subset with union P, next index i and s slots left:
   - if P ∪ C(tᵢ) ∪ (union of all later tests) ≠ target, no completion covers it;
   - if the number of still-missing requirements exceeds s · (largest later |C(t)|), no completion covers it.

Observed effect: on `max-size.csv` (18 tests, minimum 11) plain enumeration evaluated 199,383 subsets. The pruned search reached 3,399 nodes for the same answer.

**Complexity.** Worst case O(2^n · n) word operations for plain search with prefix unions, O(n) extra space for the recursion. Minimum set cover is NP-hard (Karp 1972). The exponential bound above concerns this enumeration algorithm. The input limit is what keeps exact search practical here.

## 7. Independent checks

- `CoverageVerifier` decides feasibility with `java.util.Set` operations only. It never reads a bit mask.
- `BfsOracle` (test code) computes the minimum size by breadth-first search over sets of covered requirements. BFS reaches each state first at its shortest distance, so the distance of the target state is the minimum number of tests.
- The exhaustive tests compare the exact solver with the oracle on every Boolean matrix of a given shape.

The verifier establishes coverage. The exact search and its proof establish optimality. Neither establishes fault detection.

## 8. When does greedy lose?

**Claim.** For a feasible U with |U| ≤ 3, greedy is optimal.

*Proof.* For U = ∅ the empty suite is optimal. For nonempty U, let d be the largest |C(t)|. If d = |U|, both need one test. If |U| = 3 and d = 2, greedy takes a 2-set and then one more test, so it uses 2; no single test covers U, so the optimum is also 2. If d = 1, every test covers one requirement and both use |U| tests. Smaller universes follow the same way. ∎

So the mandatory check over all 4,096 matrices with 3 requirements and 4 tests can never show greedy losing. TestTrim also enumerates larger shapes; [TESTING.md](TESTING.md) lists the observed counts. In the six enumerated shapes, every greedy loss has a tie for maximum marginal gain. The shipped ten-requirement demo is tie-free. A smaller tie-free example has rows {1,2,3,4,5}, {1,2,6,7} and {3,4,5,8}. Greedy gains 5, 2, 1 with unique winners, while the second and third rows form a minimum cover.

## 9. Measured coverage and line blocks

In the Testing Lab, T is the set of passing tests and U is the set of source lines the full suite executes. C(t) is the set of lines test t executes when it runs alone. The model is checked before it is used: ⋃ C(t) over all t must equal U.

Define the support of a line as sup(ℓ) = { t ∈ T : ℓ ∈ C(t) }, and let ℓ ~ ℓ′ when sup(ℓ) = sup(ℓ′). This is an equivalence relation: it is equality of a function's values, so it is reflexive, symmetric and transitive. Its classes are the blocks B01, B02, ...

**Claim.** S ⊆ T covers every line of U if and only if S covers at least one line of every block.

*Proof.* (⇒) A cover of all lines covers each line, so each block. (⇐) Let S cover a line ℓ of block B, so some t ∈ S has t ∈ sup(ℓ). Every ℓ′ in B has sup(ℓ′) = sup(ℓ), so t covers ℓ′ too. Every line lies in some block, so S covers U. ∎

The block model has exactly the same feasible subsets as the line model, so it preserves the minimum cardinality and every minimizer. Greedy scores blocks with equal weight, so its marginal gains and pick order may differ from greedy on raw lines. Checkout’s 80 baseline lines formed 33 or 34 blocks on the verified toolchains.

Equal line coverage does not mean equal fault detection. A test can execute a line without checking the value it computes. The fault check in [TESTING.md](TESTING.md) shows a reduced suite that executes all 80 lines and still misses a boundary defect.

## 10. Lower bounds in exact search

A lower bound L is valid when L ≤ the minimum cover size for every input. Exact search by increasing k may start at k = L, and it may cut a branch with s free slots whenever L for the still-missing requirements is larger than s. A valid bound never removes a cover of the current size, so the returned subset is unchanged.

The counting bound ⌈|W| / d⌉ uses the current coverable target W and the largest coverage d among its available tests. It is valid because k tests cover at most k · d target requirements. An empty target has bound zero.

For the S1 bound, at a node let A be the available suffix of tests and M the requirements still missing. The support of r ∈ M is P(r) = {t ∈ A : r ∈ C(t)}. Select a set Q of requirements whose nonempty supports are pairwise disjoint. Any completion must select a test from each P(r) with r ∈ Q. The selected tests witnessing different requirements in Q are distinct, so every completion needs at least |Q| tests. The solver checks suffix reachability before invoking the bound. Infeasible declared inputs use W = ⋃ C(t) for the partial search and keep the infeasibility result for U.

The implementation builds test support masks, insertion-sorts by support cardinality and then requirement index, and accepts a row when its support is disjoint from the union of accepted supports. The witness mask contains the accepted requirement bits. This packing is deterministic and need not be a largest packing. With m missing requirements and n available tests, the pass costs O(mn + m²) time and O(m) extra space.

Use max(counting, packing), since each bound holds for the same completion. Adding them can double count tests. For example, a single test covering a single requirement yields both bounds equal to one and optimum one. At the root a sharper lower bound rules out smaller sizes. Within a level, a cut removes only prefixes that cannot be completed in the remaining slots. The remaining candidates keep their natural-ID tuple order, so minimum size and deterministic tie-breaking are preserved.

In the demo, R10 has support {T4} and R1 has support {T1,T3}. They certify two tests, matching counting. For rows ABCD, ABCE and ABCF, the supports of D, E and F are three distinct singletons. They certify three tests where counting gives ⌈6/4⌉ = 2. The [S1 task notes](tasks/S1-disjoint-support-bound.md) give further worked examples and [TESTING.md](TESTING.md#final-technical-verification) records nodes, cuts and timings.

## References

- R. M. Karp. Reducibility among combinatorial problems. *Complexity of Computer Computations*, 1972.
- D. S. Johnson. Approximation algorithms for combinatorial problems. *J. Computer and System Sciences* 9(3), 1974.
- V. Chvátal. A greedy heuristic for the set-covering problem. *Mathematics of Operations Research* 4(3), 1979.
- K. H. Rosen. *Discrete Mathematics and Its Applications*, 8th ed. McGraw-Hill, 2019.
