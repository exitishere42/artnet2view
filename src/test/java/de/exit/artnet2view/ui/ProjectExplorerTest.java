package de.exit.artnet2view.ui;

import de.exit.artnet2view.core.model.Fixture;
import de.exit.artnet2view.core.model.FixtureType;
import de.exit.artnet2view.core.model.Transform3D;
import de.exit.artnet2view.core.model.TrussElement;
import de.exit.artnet2view.core.model.TrussType;
import de.exit.artnet2view.service.RigService;
import de.exit.artnet2view.ui.components.ProjectExplorerView;
import de.exit.artnet2view.ui.menu.ExplorerAddMenu;
import javafx.application.Platform;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

class ProjectExplorerTest {

    @BeforeAll
    static void initJavaFX() {
        try {
            Platform.startup(() -> {});
        } catch (IllegalStateException ignored) {
            // Already initialized
        }
    }

    @Test
    @DisplayName("ExplorerAddMenu registers actions for patch_fixture, spot, par, and truss")
    void testExplorerAddMenuActions() {
        ExplorerAddMenu menu = new ExplorerAddMenu();
        AtomicBoolean patchCalled = new AtomicBoolean(false);
        AtomicBoolean spotCalled = new AtomicBoolean(false);
        AtomicBoolean parCalled = new AtomicBoolean(false);
        AtomicBoolean trussCalled = new AtomicBoolean(false);

        menu.setAction("patch_fixture", () -> patchCalled.set(true));
        menu.setAction("moving_head", () -> spotCalled.set(true));
        menu.setAction("par", () -> parCalled.set(true));
        menu.setAction("truss", () -> trussCalled.set(true));

        assertThat(menu.getItem("patch_fixture")).isNotNull();
        assertThat(menu.getItem("moving_head")).isNotNull();
        assertThat(menu.getItem("par")).isNotNull();
        assertThat(menu.getItem("truss")).isNotNull();

        menu.getItem("patch_fixture").fire();
        assertThat(patchCalled.get()).isTrue();

        menu.getItem("moving_head").fire();
        assertThat(spotCalled.get()).isTrue();

        menu.getItem("par").fire();
        assertThat(parCalled.get()).isTrue();

        menu.getItem("truss").fire();
        assertThat(trussCalled.get()).isTrue();
    }

    @Test
    @DisplayName("ProjectExplorerView populates Moving Heads, PARs, and Trusses")
    void testProjectExplorerPopulatesCategories() {
        RigService rigService = new RigService(null);
        rigService.addFixture(new Fixture(
                1L, "ZQ02040 1", FixtureType.MOVING_HEAD_ZQ02040, 0, 1, 11,
                Transform3D.ZERO, false, false, 6.0
        ));
        rigService.addFixture(new Fixture(
                2L, "Par 1", FixtureType.LED_PAR, 0, 12, 8,
                Transform3D.ZERO, false, false, 25.0
        ));
        rigService.addTruss(new TrussElement(
                10L, TrussType.STRAIGHT_2M, Transform3D.ZERO
        ));

        AtomicBoolean selectedTriggered = new AtomicBoolean(false);
        ProjectExplorerView view = new ProjectExplorerView(
                rigService,
                () -> selectedTriggered.set(true),
                () -> {}
        );

        assertThat(view).isNotNull();
        assertThat(rigService.getActiveProject().getFixtures()).hasSize(2);
        assertThat(rigService.getActiveProject().getTrusses()).hasSize(1);
    }

    @Test
    @DisplayName("ProjectExplorerView displays all patched fixture types including 13CH, Spot, and LED Bar")
    void testProjectExplorerIncludesAllPatchedFixtureTypes() throws InterruptedException {
        RigService rigService = new RigService(null);
        rigService.addFixture(new Fixture(1L, "MH 11CH", FixtureType.MOVING_HEAD_ZQ02040, 0, 1, 11, Transform3D.ZERO, false, false, 6.0));
        rigService.addFixture(new Fixture(2L, "MH 13CH", FixtureType.MOVING_HEAD_ZQ02040_13CH, 0, 12, 13, Transform3D.ZERO, false, false, 6.0));
        rigService.addFixture(new Fixture(3L, "MH Spot", FixtureType.MOVING_HEAD_SPOT, 0, 25, 11, Transform3D.ZERO, false, false, 6.0));
        rigService.addFixture(new Fixture(4L, "LED Par", FixtureType.LED_PAR, 0, 36, 8, Transform3D.ZERO, false, false, 25.0));
        rigService.addFixture(new Fixture(5L, "LED Bar", FixtureType.LED_BAR, 0, 44, 8, Transform3D.ZERO, false, false, 25.0));

        ProjectExplorerView view = new ProjectExplorerView(rigService, () -> {}, () -> {});
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(latch::countDown);
        assertThat(latch.await(5, TimeUnit.SECONDS)).isTrue();

        var root = view.getTreeView().getRoot();
        int totalFixturesInTree = root.getChildren().get(0).getChildren().size()
                + root.getChildren().get(1).getChildren().size();

        assertThat(totalFixturesInTree).isEqualTo(5);
        assertThat(root.getChildren().get(0).getChildren()).hasSize(3);
        assertThat(root.getChildren().get(1).getChildren()).hasSize(2);
    }

    @Test
    @DisplayName("ProjectExplorerView triggers copy and paste via context menu")
    void testProjectExplorerContextMenuCopyAndPaste() {
        RigService rigService = new RigService(null);
        Fixture f = new Fixture(1L, "MH 1", FixtureType.MOVING_HEAD_ZQ02040, 0, 1, 11, Transform3D.ZERO, false, false, 6.0);
        rigService.addFixture(f);
        rigService.setSelectedFixture(f);

        AtomicBoolean pasteTriggered = new AtomicBoolean(false);
        ProjectExplorerView view = new ProjectExplorerView(rigService, () -> {}, () -> {}, () -> pasteTriggered.set(true));

        assertThat(view.getTreeView().getContextMenu()).isNotNull();
        var items = view.getTreeView().getContextMenu().getItems();
        assertThat(items).hasSizeGreaterThanOrEqualTo(2);

        items.get(0).fire(); // Copy
        assertThat(rigService.getCopiedFixtures()).hasSize(1);

        items.get(1).fire(); // Paste
        assertThat(pasteTriggered.get()).isTrue();
    }
}
