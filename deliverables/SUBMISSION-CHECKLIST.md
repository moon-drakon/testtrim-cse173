# Submission checklist

TestTrim, CSE173 Discrete Mathematics, Section 04, Group 02, North South University.

This list tracks what exists and what the team still has to do. It does not replace the instructor's instructions. Confirm the file naming rules, the submission channel and the deadline with the instructor before submitting. Use the stated 60-second demo and three 160-second speaking slots. Ask the instructor about any additional submission rules.

## Package contents

| Item | Path | Status |
|---|---|---|
| Final report, PDF (8 pages including the cover) | `deliverables/TestTrim-Report.pdf` | Eight pages verified, team sign-off pending |
| Final report, DOCX | `deliverables/TestTrim-Report.docx` | Checked against the PDF, team sign-off pending |
| Presentation, 9 slides, 16:9 | `deliverables/TestTrim-Presentation.pptx` | Nine slides rendered and reviewed, team sign-off pending |
| Speaker scripts with timestamps | `deliverables/Presentation-Scripts.md` | Written, stopwatch rehearsal pending |
| Demo shot plan, voice-over and footage notes | `deliverables/Demo-Script.md` | Written |
| Demo video (60 s) | `TestTrim-Demo.mp4`, attached to the v0.1.0 GitHub release | Real footage, disclosed synthetic narration, verified: 1,800 frames, 60.000 s |
| README with screenshots | `README.md`, `docs/screenshots/` | Done |
| Mathematics and proofs | `docs/MATHEMATICS.md` | Done |
| Architecture | `docs/ARCHITECTURE.md`, `docs/diagrams/` | Done |
| Testing and verification evidence | `docs/TESTING.md`, `docs/RELEASE-VERIFICATION.md` | Done |
| Contribution record | `docs/CONTRIBUTIONS.md` | Member entries pending |
| Private study guides | `local/guides/` (not public) | Written |

## Verified figures

Use only these figures in the report, slides, video and viva. Each one comes from a local run.

| Figure | Value |
|---|---|
| Automated tests per toolchain | 115 unit and 19 integration, 0 failures, errors or skips (Temurin 21.0.12 and OpenJDK 25.0.4) |
| BFS oracle comparisons | 102,400 matrices |
| Exhaustive study | 2,203,648 matrices, 1,769,088 feasible, 38,616 greedy losses |
| S1 bound validity | 96,663 suffix and target states |
| S1 same subset | 56,408 instances |
| S1 on feasible 4 × 4 | nodes 182,778 → 144,018 (21.2% fewer), pruned 82,387 → 54,679, slower median time |
| Checkout suite | 16 pass, 1 disabled, 80 of 81 lines covered |
| Reduction | Greedy 10, Exact 10, unique minimum, 37.5% fewer tests |
| Reduced reruns | 10/10 pass, all 80 baseline lines kept |
| Blocks | 33 on JDK 21, 34 on JDK 25 |
| Defect | detected by the full suite, missed by both reduced suites; failing original suite blocked (exit 4) |

Never describe 80/80 baseline retention as 100% application coverage. Never claim that a coverage-preserving suite keeps fault detection.

## Presentation schedule

| Time | Part | Speaker |
|---|---|---|
| Before 00:00 | Direct public link to the final report | Tazrian Islam Tasin |
| 00:00–01:00 | Demo video | None |
| 01:00–03:40 | Slides 1 to 3 | Shibli Rahman Moon |
| 03:40–06:20 | Slides 4 to 6 | Tazrian Islam Tasin |
| 06:20–09:00 | Slides 7 to 9 | Mohammad Hamim |

Each speaking slot is 160 seconds, including the handover.

## Before submission

- [ ] Confirm the filename, submission channel and deadline, any required report template or cover fields, and how the video and slides should be delivered.
- [ ] Confirm the instructor's policy on AI coding assistance and complete any disclosure it requires.
- [ ] Each member reads the full report and slides and signs off.
- [ ] Each member fills in their row of the record table in `docs/CONTRIBUTIONS.md`.
- [ ] Shibli gives personal sign-off on task S1 in `docs/tasks/README.md`.
- [ ] Tasin signs off on verification tasks V2 and V3.
- [ ] Hamim checks the desktop app by keyboard and with native file dialogs on a second operating system.
- [x] Report cover uses typography only. The university logo could not be verified from an official source, so it is left out. The department name was checked against the department's official site.
- [ ] Ask whether the instructor's name or a submission date is required on the cover.
- [ ] Confirm that the course allows synthetic narration. If not, a team member records the lines in `Demo-Script.md`.
- [ ] Watch the final video as a team and check it against `Demo-Script.md`.
- [ ] Each speaker completes three timed runs; the team completes one full timed run.
- [ ] Run `./mvnw -B clean verify` once more on the final commit.

## Publication (team decision)

- [x] Publication approved: public repository `testtrim-cse173`, default branch `main`, release `v0.1.0` (2026-12-20).
- [x] Staged files reviewed for private records, machine paths and secrets. Student IDs in the academic files were approved for publication.
- [x] The initial snapshot is one genuine commit by its actual committer, with no co-author trailers. Assistance is recorded in `docs/CONTRIBUTIONS.md`.
- [x] Hosted CI passed on all four matrix jobs (Ubuntu and Windows, Java 21 and 25).
- [x] Direct public link to the final report recorded below.

### Publication record

| Item | Value |
|---|---|
| Repository | https://github.com/moon-drakon/testtrim-cse173 (public, branch `main`) |
| Initial commit | `67517d58bc8e4ee05fe095656fcbc54d2386164b` |
| Hosted CI | [Run 50601722343](https://github.com/moon-drakon/testtrim-cse173/actions/runs/50601722343): four jobs passed |
| Report link for Tasin | https://github.com/moon-drakon/testtrim-cse173/blob/67517d58bc8e4ee05fe095656fcbc54d2386164b/deliverables/TestTrim-Report.pdf |
| Release | https://github.com/moon-drakon/testtrim-cse173/releases/tag/v0.1.0 |

The report link is pinned to the initial commit, so later commits do not change the file it opens.

## Presentation day

- [ ] Tasin gives the instructor the direct public GitHub link to the final report at the start.
- [ ] Demo video plays 00:00 to 01:00.
- [ ] Shibli 01:00 to 03:40, Tasin 03:40 to 06:20, Hamim 06:20 to 09:00.
- [ ] Laptop charged, slides and video copied locally, offline copy of the report ready.
