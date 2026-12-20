package testtrim.ui;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import testtrim.model.CoverageModel;
import testtrim.model.DatasetException;

/** Mutable copy of a dataset for the editor. Every edit is checked before it is applied. */
final class DatasetDraft {

    private String name;
    private final List<String> requirements = new ArrayList<>();
    private final Map<String, Set<String>> tests = new LinkedHashMap<>();

    static DatasetDraft from(CoverageModel model) {
        DatasetDraft draft = new DatasetDraft();
        draft.name = model.name();
        draft.requirements.addAll(model.requirementIds());
        model.coverageRelation().forEach((test, covered) -> draft.tests.put(test, new LinkedHashSet<>(covered)));
        return draft;
    }

    static DatasetDraft blank() {
        DatasetDraft draft = new DatasetDraft();
        draft.name = "untitled";
        for (int j = 1; j <= 4; j++) {
            draft.requirements.add("R" + j);
        }
        for (int i = 1; i <= 3; i++) {
            draft.tests.put("T" + i, new LinkedHashSet<>());
        }
        return draft;
    }

    CoverageModel build() throws DatasetException {
        return CoverageModel.of(name, requirements, tests);
    }

    String name() {
        return name;
    }

    void rename(String newName) {
        name = newName == null || newName.isBlank() ? "untitled" : newName.trim();
    }

    List<String> requirements() {
        return List.copyOf(requirements);
    }

    List<String> tests() {
        return List.copyOf(tests.keySet());
    }

    String nextRequirementId() {
        return nextId("R", requirements);
    }

    String nextTestId() {
        return nextId("T", tests.keySet());
    }

    private static String nextId(String prefix, java.util.Collection<String> taken) {
        int k = taken.size() + 1;
        while (taken.contains(prefix + k)) {
            k++;
        }
        return prefix + k;
    }

    void addRequirement(String id) throws DatasetException {
        checkNew(id, requirements, "requirement");
        if (requirements.size() >= CoverageModel.MAX_REQUIREMENTS) {
            throw new DatasetException("At most " + CoverageModel.MAX_REQUIREMENTS + " requirements are supported.");
        }
        requirements.add(id);
    }

    void addTest(String id) throws DatasetException {
        checkNew(id, tests.keySet(), "test");
        if (tests.size() >= CoverageModel.MAX_TESTS) {
            throw new DatasetException("At most " + CoverageModel.MAX_TESTS + " tests are supported.");
        }
        tests.put(id, new LinkedHashSet<>());
    }

    void renameRequirement(String oldId, String newId) throws DatasetException {
        if (oldId.equals(newId)) {
            return;
        }
        checkNew(newId, requirements, "requirement");
        requirements.set(requirements.indexOf(oldId), newId);
        for (Set<String> covered : tests.values()) {
            if (covered.remove(oldId)) {
                covered.add(newId);
            }
        }
    }

    void renameTest(String oldId, String newId) throws DatasetException {
        if (oldId.equals(newId)) {
            return;
        }
        checkNew(newId, tests.keySet(), "test");
        Map<String, Set<String>> copy = new LinkedHashMap<>();
        tests.forEach((id, covered) -> copy.put(id.equals(oldId) ? newId : id, covered));
        tests.clear();
        tests.putAll(copy);
    }

    void removeRequirement(String id) {
        requirements.remove(id);
        tests.values().forEach(covered -> covered.remove(id));
    }

    void removeTest(String id) {
        tests.remove(id);
    }

    void toggle(String test, String requirement) {
        Set<String> covered = tests.get(test);
        if (covered != null && requirements.contains(requirement) && !covered.remove(requirement)) {
            covered.add(requirement);
        }
    }

    private static void checkNew(String id, java.util.Collection<String> existing, String kind) throws DatasetException {
        if (!CoverageModel.isValidId(id)) {
            throw new DatasetException("Invalid " + kind + " ID \"" + id + "\": use 1-32 letters, digits, '_', '-' or '.'.");
        }
        if (existing.contains(id)) {
            throw new DatasetException("A " + kind + " named " + id + " already exists.");
        }
    }
}
