package testtrim.lab;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DefectiveSuiteIT {

    @TempDir
    Path work;

    @Test
    void failingOriginalSuiteBlocksOptimisation() throws Exception {
        TestingLab lab = new TestingLab(LabTools.locate(), work, Duration.ofSeconds(120));
        lab.prepare(ExampleProject.CHECKOUT_DEFECT);
        TestingLab.Original original = lab.runOriginal();
        assertTrue(original.blocked());
        List<TestOutcome> failed = original.run().outcomes().stream().filter(TestOutcome::failed).toList();
        assertEquals(1, failed.size());
        assertEquals("deliveryIsFreeFromExactlyTwoThousandTaka", failed.get(0).id().method());
        assertTrue(failed.get(0).message().contains("6000"), failed.get(0).message());
        assertThrows(IllegalStateException.class, () -> lab.collectAndOptimize(null));
    }
}
