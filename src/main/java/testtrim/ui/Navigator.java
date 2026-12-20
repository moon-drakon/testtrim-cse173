package testtrim.ui;

import testtrim.io.SampleDatasets;
import testtrim.model.CoverageModel;

interface Navigator {

    void show(String navLabel);

    void openCsv();

    void loadSample(SampleDatasets.Sample sample);

    /** Asks before unsaved edits are replaced. Returns false when the user cancels. */
    boolean confirmDiscard(String action);

    void loadMeasured(CoverageModel model, String source);

    void exportMeasured(CoverageModel model);
}
