package testtrim.ui;

import java.awt.BorderLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.JEditorPane;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.StyleSheet;
import testtrim.Format;
import testtrim.algorithms.CoverAnalysis;
import testtrim.algorithms.ExactSetCoverSolver;
import testtrim.model.CoverageModel;

/** Explains the current result in mathematical terms, generated from the actual analysis. */
final class AnalysisPage extends Page {

    static final String NAV = "Mathematical Analysis";

    private final JEditorPane pane = new JEditorPane();

    AnalysisPage(AppState state) {
        super(state, NAV, "Definitions, proofs and counts for the loaded dataset");
        HTMLEditorKit kit = new HTMLEditorKit();
        StyleSheet css = kit.getStyleSheet();
        String sans = Theme.BASE.getFamily();
        String mono = Theme.MONO.getFamily();
        css.addRule("body { font-family: '" + sans + "'; font-size: 13pt; color: #C9CED5; background: #1A1D21; margin: 6px 10px; }");
        css.addRule("h2 { font-size: 14pt; color: #E6E8EB; margin-top: 18px; margin-bottom: 6px; }");
        css.addRule("p { margin-top: 4px; margin-bottom: 6px; }");
        css.addRule("code { font-family: '" + mono + "'; color: #E6E8EB; }");
        css.addRule(".math { font-family: '" + sans + "'; color: #E6E8EB; background: #22262B; padding: 6px; margin: 6px 0; }");
        css.addRule(".ok { color: #3FB97F; }");
        css.addRule(".warn { color: #E2A33C; }");
        css.addRule(".bad { color: #E5604F; }");
        css.addRule(".muted { color: #8A929D; }");
        css.addRule("td { padding: 3px 14px 3px 0; color: #C9CED5; }");
        css.addRule("th { padding: 3px 14px 3px 0; color: #8A929D; text-align: left; font-size: 11pt; }");
        pane.setEditorKit(kit);
        pane.setEditable(false);
        pane.setBackground(Theme.SURFACE);
        pane.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        Card card = new Card(new BorderLayout());
        card.add(Ui.scroll(pane), BorderLayout.CENTER);
        setBody(card);
    }

    @Override
    String navLabel() {
        return NAV;
    }

    @Override
    void refresh(Analysis a) {
        pane.setText(html(a));
        pane.setCaretPosition(0);
    }

    static String html(Analysis a) {
        CoverageModel m = a.model();
        int n = m.testCount();
        int u = m.requirementCount();
        StringBuilder h = new StringBuilder("<html><body>");

        h.append("<h2>1. Model</h2>");
        h.append("<p>T is the finite set of tests, U the declared requirements, and R ⊆ T × U the coverage relation. ")
                .append("C(t) = { r ∈ U : (t, r) ∈ R } is the set covered by test t, so C is a function T → P(U).</p>");
        h.append("<div class='math'>|T| = ").append(n).append(", |U| = ").append(u).append(", |R| = ").append(m.relationSize())
                .append(" of |T × U| = ").append(n * u).append(" pairs</div>");
        h.append("<p>The Boolean matrix M has M[i][j] = 1 exactly when test i covers requirement j. ")
                .append("Each row is stored as a 64-bit mask, so a union of rows is a bitwise OR.</p>");

        h.append("<h2>2. Objective</h2>");
        h.append("<div class='math'>minimize |S| over S ⊆ T &nbsp; subject to &nbsp; ⋃<sub>t ∈ S</sub> C(t) = U<br>")
                .append("equivalently &nbsp; ∀r ∈ U ∃t ∈ S : r ∈ C(t)</div>");
        if (!a.feasible()) {
            h.append("<p class='bad'>This dataset is infeasible: ").append(Format.set(a.exact().uncoverable()))
                    .append(" lies in no C(t), so ∃r ∈ U ∀t ∈ T : r ∉ C(t). No S satisfies the constraint; ")
                    .append("the results below minimize over the coverable part ⋃<sub>t ∈ T</sub> C(t).</p>");
        }

        h.append("<h2>3. Search space</h2>");
        h.append("<p>The candidate suites are the elements of the power set P(T), and |P(T)| = 2<sup>").append(n)
                .append("</sup> = ").append(Format.count(1L << n)).append(". Grouped by size, Σ<sub>k</sub> C(")
                .append(n).append(", k) = 2<sup>").append(n).append("</sup>.</p>");
        CoverAnalysis.PowerSetSummary ps = a.powerSet();
        if (ps != null) {
            h.append("<table><tr><th>Subsets of T</th><th>Covers</th><th>Minimum size</th><th>Minimum covers</th>")
                    .append("<th>Inclusion-minimal covers</th><th>Exact covers</th></tr><tr><td>")
                    .append(Format.count(ps.subsets())).append("</td><td>").append(Format.count(ps.covers()))
                    .append("</td><td>").append(ps.minimumSize()).append("</td><td>").append(Format.count(ps.minimumCovers()))
                    .append("</td><td>").append(Format.count(ps.inclusionMinimalCount())).append("</td><td>")
                    .append(Format.count(ps.exactCovers())).append("</td></tr></table>");
            List<String> listed = new ArrayList<>();
            for (List<String> cover : ps.inclusionMinimalCovers()) {
                listed.add(Format.set(cover));
            }
            h.append("<p>Inclusion-minimal covers").append(ps.inclusionMinimalCount() > listed.size() ? " (first " + listed.size() + ")" : "")
                    .append(": <code>").append(String.join(" &nbsp; ", listed)).append("</code></p>");
        } else if (a.feasible()) {
            h.append("<p class='muted'>The full power-set table is computed for at most ")
                    .append(CoverAnalysis.MAX_TESTS_FOR_POWER_SET).append(" tests.</p>");
        }

        if (!a.feasible()) {
            h.append("<h2>4. Coverable subset</h2><p>Let W be the union of all test coverage sets. ")
                    .append("Greedy covers W using ").append(a.greedy().size()).append(" tests. ")
                    .append("Exact search covers W using ").append(a.exact().size()).append(" tests, the minimum for W. ")
                    .append("There is no minimum cover for the full declared universe U.</p></body></html>");
            return h.toString();
        }

        h.append("<h2>4. Greedy result and inclusion-minimality</h2>");
        h.append("<p>Greedy picked <code>").append(Format.set(a.greedy().selectedIds())).append("</code>. ")
                .append("A cover S is inclusion-minimal if no proper subset of S is a cover; it suffices to check that every ")
                .append("t ∈ S covers some requirement no other member covers.</p><table><tr><th>Test</th><th>Requirements only it covers in S</th></tr>");
        for (CoverAnalysis.Contribution c : a.greedyContributions()) {
            h.append("<tr><td><code>").append(c.testId()).append("</code></td><td>")
                    .append(c.redundant() ? "<span class='warn'>none: removable</span>" : "<code>" + String.join(", ", c.uniqueRequirements()) + "</code>")
                    .append("</td></tr>");
        }
        h.append("</table>");
        if (a.greedyContributions().isEmpty()) {
            h.append("<p class='muted'>The greedy suite is empty.</p>");
        }
        h.append("<p>").append(a.greedyInclusionMinimal()
                ? "<span class='ok'>The greedy suite is inclusion-minimal.</span>"
                : "<span class='warn'>The greedy suite is not inclusion-minimal.</span>").append("</p>");

        ExactSetCoverSolver.Result e = a.exact();
        h.append("<h2>5. Why the exact result is a minimum</h2>");
        h.append("<p>Exact search considers sizes in increasing order. The counting bound skips impossible sizes, and pruning skips impossible branches. The remaining subsets keep lexicographic order. ")
                .append("It returned <code>").append(Format.set(e.selectedIds())).append("</code> with k* = ").append(e.size()).append(".</p>");
        h.append("<p><b>Claim.</b> No cover with fewer than k* tests exists. <b>Proof.</b> Suppose S were a cover with |S| = j &lt; k*. ");
        if (e.lowerBound() > 0) {
            h.append("If j &lt; ").append(e.lowerBound()).append(", then |⋃ C(t)| ≤ j · max|C(t)| &lt; |U|, a contradiction (counting bound ⌈")
                    .append(Long.bitCount(m.universeMask() & m.coverableMask())).append(" / ").append(maxCoverage(m)).append("⌉ = ")
                    .append(e.lowerBound()).append("). ");
        }
        h.append("Every level j with ").append(e.lowerBound()).append(" ≤ j &lt; k* was searched completely, and a branch was pruned only ")
                .append("when no completion could cover U, so S would have been found first. Contradiction. ∎</p>");
        h.append("<p class='muted'>Plain enumeration checked ").append(Format.count(a.plain().totalWork()))
                .append(" subsets; the pruned search reached ").append(Format.count(e.totalWork())).append(" nodes and pruned ")
                .append(Format.count(e.totalPruned())).append(" branches.</p>");

        List<String> necessary = a.necessaryTests();
        if (!necessary.isEmpty()) {
            h.append("<p>Necessary tests (the only coverer of some requirement, so every cover contains them): <code>")
                    .append(Format.set(necessary)).append("</code>.</p>");
        }

        h.append("<h2>6. Minimal versus minimum</h2>");
        if (a.gap() > 0 && a.greedyInclusionMinimal()) {
            h.append("<p class='warn'>Greedy found an inclusion-minimal cover of size ").append(a.greedy().size())
                    .append(", yet the minimum is ").append(e.size()).append(". Inclusion-minimal means no single test can be ")
                    .append("dropped; minimum means no smaller cover exists anywhere in P(T). The first property is local, the second global.</p>");
        } else if (a.gap() > 0) {
            h.append("<p class='warn'>Greedy uses ").append(a.gap()).append(" more test(s) than the minimum and its suite even contains ")
                    .append("a removable test, so it is neither minimum nor inclusion-minimal.</p>");
        } else {
            h.append("<p class='ok'>Here greedy reaches the minimum. That is not guaranteed in general; the bound is ")
                    .append("|S<sub>greedy</sub>| ≤ H(d) · |S*| where d = max|C(t)| and H(d) = 1 + 1/2 + ... + 1/d.</p>");
        }
        h.append("<p class='muted'>Greedy runs in O(|S| · |T|) mask operations. Exact search is O(2<sup>|T|</sup>) subsets in the worst case, ")
                .append("which is why input is limited to ").append(CoverageModel.MAX_TESTS).append(" tests (2<sup>18</sup> = 262,144 subsets).</p>");

        h.append("<h2>7. Set cover is not exact cover</h2>");
        List<String> overlap = CoverAnalysis.overlaps(m, a.greedy().selectedIndices());
        h.append("<p>Set cover allows a requirement to be covered more than once; exact cover demands that the chosen sets ")
                .append("partition U. ");
        if (!overlap.isEmpty()) {
            h.append("The greedy suite covers <code>").append(String.join(", ", overlap)).append("</code> more than once and is still a valid set cover. ");
        }
        List<String> exactOverlap = CoverAnalysis.overlaps(m, e.selectedIndices());
        h.append(exactOverlap.isEmpty() && a.feasible() && !e.selectedIds().isEmpty()
                ? "The exact minimum happens to be disjoint here, which is a property of this dataset, not a requirement.</p>"
                : "The exact minimum overlaps on " + (exactOverlap.isEmpty() ? "nothing" : String.join(", ", exactOverlap)) + ".</p>");

        h.append("<h2>8. Reduction and its limits</h2>");
        h.append("<p>").append(n).append(" → ").append(e.size()).append(" tests: ")
                .append(Format.reduction(n, e.size())).append(" fewer tests. ")
                .append("This reduction concerns the loaded relation. Runtime is a separate measurement, ")
                .append("and a coverage-preserving suite may still detect fewer faults.</p>");
        h.append(String.format(Locale.ROOT, "<p class='muted'>Analysis computed in %s.</p>", Format.duration(a.computeNanos())));
        h.append("</body></html>");
        return h.toString();
    }

    private static int maxCoverage(CoverageModel m) {
        int max = 0;
        for (int i = 0; i < m.testCount(); i++) {
            max = Math.max(max, Long.bitCount(m.mask(i)));
        }
        return max;
    }
}
