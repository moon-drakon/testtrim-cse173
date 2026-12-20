# Presentation scripts

Total slot: 9 minutes. The demo video plays from 00:00 to 01:00. Each speaker then has exactly 160 seconds, including the handover.

| Time | Part | Slides |
|---|---|---|
| Before 00:00 | Tasin gives the instructor the direct public GitHub link to the final report | none |
| 00:00–01:00 | Demo video (see `Demo-Script.md`) | none |
| 01:00–03:40 | Shibli Rahman Moon | 1 to 3 |
| 03:40–06:20 | Tazrian Islam Tasin | 4 to 6 |
| 06:20–09:00 | Mohammad Hamim | 7 to 9 |

The report link is Tasin's task, at the start of the presentation and outside the timed slot. Shibli speaks first and does not handle the link.

## Pace and word targets

| Speaker | Approximate words | Average words per minute across 160 seconds |
|---|---:|---:|
| Shibli | 326 | 122 |
| Tasin | 312 | 117 |
| Hamim | 322 | 121 |

These are planning averages. Use the longer slide cues for explanations, allow time for numbers and mathematical notation, and include the handover in each slot.
- Word count only estimates time. Each speaker must rehearse with a stopwatch, as described below.
- The same text is in each slide's speaker notes.

## Stopwatch rehearsal

1. Open the PPTX in slide show mode. Start a shared clock when the demo starts. Time each speaker from the assigned slot boundary.
2. Say the script at your normal speed and change slides at the marked times.
3. Stop the watch when the next speaker starts. Use the shared clock. Each slot is exactly 160 seconds, including pauses and handover. Speaker three stops at 09:00.
4. If you run over, cut your least important sentence. Do not speed up.
5. If you finish early, adjust the pace and pause briefly on the visuals. Practise the final sentence and handover against the shared clock.
6. Record three timed runs per speaker and write the times in the table at the end.
7. Run one full rehearsal with all three speakers and the video, with one person as timekeeper.

## Speaker 1: Shibli Rahman Moon (01:00–03:40)


### 01:00–01:51 · Slide 1: TestTrim: minimization is set cover

I am Shibli Rahman Moon, the assigned lead for TestTrim’s algorithms and mathematics. Every software team runs regression tests, and the suite keeps growing. Our question is simple: how few tests can we keep and still cover everything we promised to test? We model coverage as a relation R, a subset of T cross U, between tests and requirements. A suite S is a cover when, for every requirement r, there exists a test in S that covers r. When that fails, the missed requirement is a witness. Finding the smallest cover is the set cover problem, which is NP-hard.

### 01:51–02:37 · Slide 2: Greedy keeps 3 tests; the minimum is 2

Here is our demonstration matrix: four tests and ten requirements. Greedy takes the largest gain first. T1 adds six, T2 adds three, and T4 adds the last one. That is three tests, and none can be removed, so the suite is minimal. But it is not minimum. Plain exact search considers subsets in size and then lexicographic order. In the app, the counting bound rules out sizes zero and one, and the pruned search finds T3 and T4 at size two. The bound and a cover of size two prove the minimum. Minimal does not mean minimum.

### 02:37–03:40 · Slide 3: Disjoint-Support Lower Bound: Task S1

Task S1 implements a disjoint-support lower bound. The support of a requirement is the set of tests that cover it. If some requirements have pairwise disjoint supports, no single test can cover two of them, so each one needs its own test. That map from requirements to tests is injective, and that proves the bound. We combine it with the counting bound using the maximum, not the sum, because both bounds apply to the same completion. On all 50,625 feasible four-by-four matrices, search nodes fell from 182,778 to 144,018, about 21 percent, with identical answers. Median time rose on both JDKs. Computing supports adds work when the bound is evaluated. So the default solver keeps the cheaper counting bound. Tasin will now show how we verified all of this.

## Speaker 2: Tazrian Islam Tasin (03:40–06:20)


### 03:40–04:39 · Slide 4: Independent coverage and optimum checks

Thank you, Shibli. I am Tazrian Islam Tasin, and my role is research, testing and verification. The report link I shared at the start contains the full evidence. We used independent checks for coverage and optimum size. The coverage verifier uses plain Java sets and never reads the bit masks, and it names a witness for every missed requirement. The S1 tests also check witnesses with plain sets. A separate breadth-first-search oracle computes the true minimum, and it agreed with the exact solver on all 102,400 matrices of three shapes. In total, 115 unit tests and 19 integration tests pass on both Java 21 and Java 25, with zero failures, errors or skips.

### 04:39–05:31 · Slide 5: 2,203,648 Boolean matrices studied

Next, exhaustive research. For six small shapes we generated every Boolean coverage matrix, 2,203,648 in total, and solved each feasible one with both algorithms. On feasible inputs with three requirements greedy never loses, and we also prove that by case analysis. With four or five requirements, greedy used more tests on one to three percent of feasible matrices. For example, the share is 1.0 percent for four by three and 3.0 percent for five by four. Every one of those 38,616 losses involved a tie for the largest gain, and greedy was never more than one test away from the minimum.

### 05:31–06:20 · Slide 6: How to read the evidence

How should we read these results? First, the tie finding is an observation about these shapes and our fixed tie rule. It is not a theorem, and larger tie-free counterexamples exist. Second, for Task S1 we checked the bound against a brute-force minimum on 96,663 suffix and target states, and all 56,408 comparison instances returned exactly the same subset. Third, fewer search nodes is not the same as less time, so we report both, measured on the same machine. Finally, coverage is not fault detection. Hamim will now show that on a real Java test suite.

## Speaker 3: Mohammad Hamim (06:20–09:00)


### 06:20–07:19 · Slide 7: From real JUnit runs to a coverage matrix

Thank you, Tasin. I am Mohammad Hamim, and my role is application and system integration. TestTrim is a Java 21 Swing and command-line application with two modes. In declared mode, you load or edit a matrix. In measured mode, TestTrim compiles a real checkout service with seventeen JUnit tests. It runs each passing test alone in its own JVM with the JaCoCo agent, and turns the measured source lines into the same coverage model. Before measuring, it checks that the original suite passes, and it fingerprints the compiled classes, so coverage data from another build is rejected. Lines covered by exactly the same tests merge into blocks, and that keeps the minimum unchanged.

### 07:19–08:11 · Slide 8: 16 tests became 10; all 80 baseline lines stayed

Here is the real result. Sixteen passing tests became ten, a 37.5 percent reduction, and ten is the unique minimum. Both toolchains we tested chose the same ten tests, although Java 21 produced 33 blocks and Java 25 produced 34, because their line-number tables differ at one bytecode offset. TestTrim does not trust the solver alone. It reran both reduced suites with JaCoCo. All ten tests passed, and they covered all 80 lines that the full suite covered. That is 100 percent baseline retention, not 100 percent application coverage, because one of the 81 executable lines is never covered by any test.

### 08:11–09:00 · Slide 9: Same lines, missed defect

Now the most important finding. We changed one comparison in the free-delivery rule, from greater-or-equal to greater-than. The full suite catches it. Both reduced suites retained the 80 baseline lines on the healthy build. On the defective build both miss the fault. Neither selected the boundary test, whose coverage was redundant in the healthy build. If the original suite already fails, TestTrim refuses to optimize. Our limits are clear: one bundled project, line coverage only, and exponential search up to eighteen tests. Mutation testing would evaluate detection across more defects. Our conclusion: minimal is not minimum, and equal coverage is not equal fault detection. Thank you.

## Rehearsal log

| Speaker | Run 1 | Run 2 | Run 3 | Full run |
|---|---|---|---|---|
| Shibli Rahman Moon |  |  |  |  |
| Tazrian Islam Tasin |  |  |  |  |
| Mohammad Hamim |  |  |  |  |
