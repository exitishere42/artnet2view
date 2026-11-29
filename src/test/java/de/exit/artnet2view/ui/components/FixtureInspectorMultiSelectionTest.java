package de.exit.artnet2view.ui.components;

import de.exit.artnet2view.core.model.Fixture;
import de.exit.artnet2view.core.model.FixtureType;
import de.exit.artnet2view.core.model.Transform3D;
import de.exit.artnet2view.service.DatabaseService;
import de.exit.artnet2view.service.RigRepository;
import de.exit.artnet2view.service.RigService;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Label;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests verifying that FixtureInspector correctly switches to multi-selection mode
 * and updates UI nodes when multiple fixtures are selected.
 */
class FixtureInspectorMultiSelectionTest {

    private DatabaseService databaseService;
    private RigRepository rigRepository;
    private RigService rigService;
    private Fixture f1;
    private Fixture f2;

    @BeforeAll
    static void initJavaFx() {
        try {
            Platform.startup(() -> {});
        } catch (IllegalStateException ignored) {
            // Already started
        }
    }

    @BeforeEach
    void setUp() {
        this.databaseService = new DatabaseService("jdbc:h2:mem:inspector_multi_test_" + System.nanoTime() + ";DB_CLOSE_DELAY=-1");
        this.rigRepository = new RigRepository(databaseService);
        this.rigService = new RigService(rigRepository);
        rigService.getActiveProject().clearAll();

        f1 = new Fixture(
                1L, "Spot A", FixtureType.MOVING_HEAD_SPOT, 0, 1, 16,
                new Transform3D(-1.0, 2.0, 0.0, 0.0, 0.0, 0.0),
                false, false, 15.0, null
        );

        f2 = new Fixture(
                2L, "Spot B", FixtureType.MOVING_HEAD_SPOT, 0, 17, 16,
                new Transform3D(1.0, 2.0, 0.0, 0.0, 0.0, 0.0),
                false, false, 15.0, null
        );

        rigService.addFixture(f1);
        rigService.addFixture(f2);
    }

    @AfterEach
    void tearDown() {
        if (databaseService != null) {
            databaseService.close();
        }
    }

    @Test
    @DisplayName("Should display multi-selection header when multiple fixtures are selected")
    void shouldDisplayMultiSelectionHeader() {
        rigService.clearSelection();
        AtomicBoolean stageModified = new AtomicBoolean(false);
        FixtureInspector inspector = new FixtureInspector(rigService, () -> stageModified.set(true));

        // Initial state: empty
        assertThat(inspector.getEmptyLabel().isVisible()).isTrue();
        assertThat(inspector.isMultiSelectionMode()).isFalse();

        // Select both fixtures
        rigService.setSelectedFixtures(List.of(f1, f2));

        // Inspector should switch to multi-selection mode
        assertThat(inspector.isMultiSelectionMode()).isTrue();
        assertThat(inspector.getEmptyLabel().isVisible()).isFalse();
        assertThat(inspector.getContentBox().getChildren()).isNotEmpty();

        // First child is the header box containing the multi-selection label
        Node firstChild = inspector.getContentBox().getChildren().get(0);
        assertThat(firstChild).isInstanceOf(javafx.scene.layout.HBox.class);
        javafx.scene.layout.HBox header = (javafx.scene.layout.HBox) firstChild;
        boolean foundTitle = header.getChildren().stream()
                .filter(n -> n instanceof Label)
                .map(n -> ((Label) n).getText())
                .anyMatch(txt -> txt != null && txt.contains("2 Fixtures ausgewählt"));
        assertThat(foundTitle).isTrue();
    }
}
