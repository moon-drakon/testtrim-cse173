# One-minute demonstration video

The video plays from 00:00 to 01:00, before the three speakers. It uses footage of the real application, captured from its window during one packaged run, plus animated graphics of the demonstration dataset. No stock footage, mock-ups or edited numbers.

Format: 1920 × 1080, 16:9, 30 fps, 1,800 frames, H.264 video and AAC audio, burned-in English captions and a separate SRT file. No music.

## Shot plan and voice-over

| Time | Screen | Voice-over |
|---|---|---|
| 00:00–00:05 | Title, version 0.1.0, demonstration matrix | "TestTrim uses set cover to keep the fewest tests that cover everything." |
| 00:05–00:16 | Testing Lab, Checkout workflow (time-compressed) | "It compiles a real checkout service, runs each JUnit test in its own Java process, and records the lines it executes with JaCoCo." |
| 00:16–00:29 | Testing Lab result views, then the Reduction view with metric cards | "Sixteen tests become ten, a 37.5 percent reduction. Baseline coverage is retained: all 80 lines stay covered. Total coverage stays at 80 of 81." |
| 00:29–00:42 | Demonstration matrix, greedy picks then exact cover; Algorithm Comparison screenshot | "Greedy versus exact. On this small example, greedy takes the biggest gain each time and keeps three tests. Exact search proves that two are enough: T3 and T4." |
| 00:42–00:55 | `>=` changed to `>` in `DeliveryCalculator`; Fault check view | "Now we plant one boundary bug in the free-delivery rule. The full suite catches it. Both reduced suites miss it. Same line coverage, different fault detection." |
| 00:55–01:00 | Closing title: North South University, CSE173, Section 04, Group 02 | "TestTrim. By Group 02, at North South University." |

## Coverage terms on screen

The 00:16 segment shows two separate cards. Baseline retention is 80 of 80 lines: every line the full suite covered. Total application coverage is 80 of 81 executable lines, and reduction does not change it.

## Time compression

The captured Checkout workflow took 342 seconds from the first workflow step to the final result. The video shows it in 11 seconds, about 31 times faster. A label reads "Time-compressed 31× · real run 5 min 42 s" for the whole segment. The result views at 00:16 play in real time. All counts and outcomes come from that same run.

## Footage source

1. Build the release with `.\mvnw.cmd -B clean verify` on Windows PowerShell or `sh ./mvnw -B clean verify` on macOS/Linux.
2. Start the capture run with `java -jar target/testtrim.jar --capture <folder>`. It opens each page, runs the defect variant and the Checkout workflow, and saves screenshots.
3. Capture only the TestTrim window during that run, so no other window or notification enters the footage.

## Narration

The narration is synthetic. It uses the Kokoro-82M neural text-to-speech model (Apache 2.0) with the built-in `am_michael` voice, a neutral American English male voice that does not imitate any real person. If the instructor requires a human voice, a team member records the same lines; each must fit its segment with about half a second to spare.

## Status

| Item | Status |
|---|---|
| Shot plan and voice-over | Written |
| Screen footage | Captured from a real run |
| Video edit, captions and SRT | Rendered and verified: 60.000 s, 1,800 frames |
| Voice-over | Synthetic neural voice, disclosed; human recording only if the instructor requires it |
| Team review of the final video | Pending |
