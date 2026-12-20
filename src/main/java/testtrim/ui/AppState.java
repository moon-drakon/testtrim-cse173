package testtrim.ui;

import java.util.ArrayList;
import java.util.List;
import testtrim.model.CoverageModel;
import testtrim.model.DatasetException;

/** The current dataset and its analysis. Pages register as listeners and redraw on change. */
final class AppState {

    /** Declared coverage is typed in or loaded from CSV. Measured coverage comes from JaCoCo runs. */
    enum Mode {
        DECLARED("Declared coverage"), MEASURED("Measured coverage");

        final String label;

        Mode(String label) {
            this.label = label;
        }
    }

    interface Edit {
        void apply(DatasetDraft draft) throws DatasetException;
    }

    private final List<Runnable> listeners = new ArrayList<>();
    private DatasetDraft draft;
    private Analysis analysis;
    private String source = "";
    private Mode mode = Mode.DECLARED;
    private boolean dirty;

    void onChange(Runnable listener) {
        listeners.add(listener);
    }

    void load(CoverageModel model, String sourceDescription) {
        load(model, sourceDescription, Mode.DECLARED);
    }

    void load(CoverageModel model, String sourceDescription, Mode loadedMode) {
        draft = DatasetDraft.from(model);
        source = sourceDescription;
        mode = loadedMode;
        dirty = false;
        recompute(model);
    }

    void edit(Edit edit) throws DatasetException {
        DatasetDraft before = DatasetDraft.from(analysis.model());
        try {
            edit.apply(draft);
            CoverageModel model = draft.build();
            dirty = true;
            if (mode == Mode.MEASURED) {
                mode = Mode.DECLARED;
                source = "edited from " + source;
            }
            recompute(model);
        } catch (DatasetException e) {
            draft = before;
            throw e;
        }
    }

    private void recompute(CoverageModel model) {
        analysis = Analysis.of(model);
        listeners.forEach(Runnable::run);
    }

    DatasetDraft draft() {
        return draft;
    }

    Analysis analysis() {
        return analysis;
    }

    CoverageModel model() {
        return analysis.model();
    }

    String source() {
        return source;
    }

    void setSource(String description) {
        source = description;
    }

    Mode mode() {
        return mode;
    }

    boolean dirty() {
        return dirty;
    }

    void markSaved(String description) {
        source = description;
        dirty = false;
        listeners.forEach(Runnable::run);
    }
}
