# Contributions

TestTrim is a three-person project for CSE173, North South University, Section 04, Group 02. Each member owns one area and must be able to explain, change and defend it. Each member also reviews another member's area.

This file has two parts. **Proposed ownership** says who is responsible for an area. **Record** lists work that a member did personally. An area in the first table is not a claim in the second.

## Members

| Member | ID | Role |
|---|---|---|
| Shibli Rahman Moon | 2534187042 | Core Algorithm and Mathematical Research Lead |
| Tazrian Islam Tasin | 2412569042 | Research, Testing and Verification Lead |
| Mohammad Hamim | 2422371642 | Application and System Integration Lead |

## Proposed ownership

| Member | Owns |
|---|---|
| Shibli Rahman Moon | `model/`, `algorithms/` (solvers, `LowerBound`, `BoundComparison`, `ExhaustiveStudy`), `docs/MATHEMATICS.md`, proofs and complexity |
| Tazrian Islam Tasin | `verification/`, `BfsOracle`, exhaustive and acceptance tests, `lab/` integration tests, `examples/`, `docs/TESTING.md` |
| Mohammad Hamim | `ui/`, `io/`, `cli/`, `lab/` runner and workspace, `Main`, `docs/ARCHITECTURE.md`, demo video |

## Review pairs

| Author area | Reviewer |
|---|---|
| Algorithms, model and the S1 bound | Tazrian Islam Tasin |
| Verification, tests and examples | Mohammad Hamim |
| GUI, CLI, CSV and the lab pipeline | Shibli Rahman Moon |

## Open tasks

[docs/tasks](tasks/README.md) lists each member's task with its checks and [completion criteria](tasks/README.md#completion-criteria): S1 for Shibli, V2 and V3 for Tasin, A1 to A3 for Hamim. V1 is deferred by the feature freeze. The [technical verification record](RELEASE-VERIFICATION.md) lists implemented and verified features. Member review, personal work records and viva preparation remain with the assigned owners.

## Record

Add a row only for work the named member did. Link evidence such as a commit or pull request when it exists. Describe any tool assistance according to the instructor’s rules.

| Date | Member | Work done | Commit or PR |
|---|---|---|---|
| | | | |

## Assisted technical work

Large parts of the code, tests and documentation in this repository were written with AI coding assistance, directed by the team. Shibli Rahman Moon typed steps 1 and 2 of `DisjointSupportBound.compute` in a guided session. The S1 implementation supplied for this release, including those steps, was completed with ChatGPT coding assistance, as disclosed in the release brief. The release audit enabled the tests, independently checked witnesses and exact results, and added assisted verification and product fixes. These records establish the code and results in the workspace. Each member should document their own specific implementation, review or testing and any required disclosure before submission.

The demonstration video was assembled with AI assistance in Remotion from footage of a real application run and the verified results. Its narration is synthetic: the Kokoro-82M text-to-speech model (Apache 2.0) with its built-in `am_michael` voice. It does not imitate any real person. A team member can replace it with a recorded voice if the instructor requires one.

## Viva readiness

Each member should be able to answer, without notes:

- How the CSV or the measured runs become a `CoverageModel`, and what a 64-bit mask stores.
- Why greedy can return an inclusion-minimal suite that is not minimum, using the demo dataset.
- Why the exact search result is a minimum, and what the tie rule is.
- What the verifier proves and what it does not prove.
- Why merging lines into blocks keeps the minimum, and why equal line coverage does not mean equal fault detection.
