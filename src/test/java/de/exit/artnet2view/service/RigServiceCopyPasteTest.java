package de.exit.artnet2view.service;

import de.exit.artnet2view.core.fixture.ChannelDefinition;
import de.exit.artnet2view.core.fixture.ChannelType;
import de.exit.artnet2view.core.fixture.DmxMode;
import de.exit.artnet2view.core.model.Fixture;
import de.exit.artnet2view.core.model.FixtureType;
import de.exit.artnet2view.core.model.Transform3D;
import de.exit.artnet2view.core.model.TrussElement;
import de.exit.artnet2view.core.model.TrussType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RigServiceCopyPasteTest {

    private DatabaseService databaseService;
    private RigRepository rigRepository;
    private RigService rigService;

    @BeforeEach
    void setUp() {
        this.databaseService = new DatabaseService("jdbc:h2:mem:copypaste_test_" + System.nanoTime() + ";DB_CLOSE_DELAY=-1");
        this.rigRepository = new RigRepository(databaseService);
        this.rigService = new RigService(rigRepository);
        rigService.getActiveProject().clearAll();
    }

    @AfterEach
    void tearDown() {
        if (databaseService != null) {
            databaseService.close();
        }
    }

    @Test
    @DisplayName("Should copy fixture and paste it at the position of another selected element")
    void testCopyAndPasteFixtureAtTargetTransform() {
        DmxMode mode = new DmxMode("11CH", List.of(
                new ChannelDefinition(0, "Pan", ChannelType.PAN, 0, false),
                new ChannelDefinition(1, "Tilt", ChannelType.TILT, 0, false)
        ));

        Fixture fix1 = new Fixture(
                1L,
                "Moving Head A",
                FixtureType.MOVING_HEAD_SPOT,
                0,
                1,
                11,
                new Transform3D(-2.0, -3.5, 0.0, 0, 0, 0),
                false,
                false,
                15.0,
                mode
        );
        rigService.addFixture(fix1);

        Fixture fix2 = new Fixture(
                2L,
                "Moving Head B",
                FixtureType.MOVING_HEAD_SPOT,
                0,
                12,
                11,
                new Transform3D(4.0, -1.0, 2.0, 10, 20, 0),
                false,
                false,
                15.0,
                mode
        );
        rigService.addFixture(fix2);

        // 1. Select fix1 and copy
        rigService.setSelectedFixture(fix1);
        rigService.copySelection();
        assertThat(rigService.hasCopiedItem()).isTrue();
        assertThat(rigService.getCopiedFixture()).isEqualTo(fix1);

        // 2. Select fix2 (target position)
        rigService.setSelectedFixture(fix2);

        // 3. Paste
        boolean pasted = rigService.pasteSelection(() -> 100L);
        assertThat(pasted).isTrue();

        // 4. Verification
        List<Fixture> fixtures = rigService.getActiveProject().getFixtures();
        assertThat(fixtures).hasSize(3);

        Fixture pastedFix = rigService.getSelectedFixture();
        assertThat(pastedFix).isNotNull();
        assertThat(pastedFix.id()).isEqualTo(100L);
        assertThat(pastedFix.name()).isEqualTo("Moving Head A (Copy)");
        assertThat(pastedFix.dmxMode()).isEqualTo(mode);
        assertThat(pastedFix.type()).isEqualTo(FixtureType.MOVING_HEAD_SPOT);
        // Position must match fix2 (the selected target)
        assertThat(pastedFix.transform().x()).isEqualTo(4.0);
        assertThat(pastedFix.transform().y()).isEqualTo(-1.0);
        assertThat(pastedFix.transform().z()).isEqualTo(2.0);
        // DMX start address should be auto-assigned to next free channel (23)
        assertThat(pastedFix.startChannel()).isEqualTo(23);
    }

    @Test
    @DisplayName("Should copy truss and paste it at target transform")
    void testCopyAndPasteTrussAtTargetTransform() {
        TrussElement truss1 = new TrussElement(
                10L,
                TrussType.STRAIGHT_2M,
                new Transform3D(0.0, -3.5, 0.0, 0, 0, 0)
        );
        rigService.addTruss(truss1);

        TrussElement truss2 = new TrussElement(
                20L,
                TrussType.STRAIGHT_2M,
                new Transform3D(3.0, -2.0, 1.0, 0, 45, 0)
        );
        rigService.addTruss(truss2);

        // 1. Select truss1 and copy
        rigService.setSelectedTruss(truss1);
        rigService.copySelection();
        assertThat(rigService.hasCopiedItem()).isTrue();
        assertThat(rigService.getCopiedTruss()).isEqualTo(truss1);

        // 2. Select truss2 (target)
        rigService.setSelectedTruss(truss2);

        // 3. Paste
        boolean pasted = rigService.pasteSelection(() -> 200L);
        assertThat(pasted).isTrue();

        // 4. Verify
        List<TrussElement> trusses = rigService.getActiveProject().getTrusses();
        assertThat(trusses).hasSize(3);

        TrussElement pastedTruss = rigService.getSelectedTruss();
        assertThat(pastedTruss).isNotNull();
        assertThat(pastedTruss.id()).isEqualTo(200L);
        assertThat(pastedTruss.type()).isEqualTo(TrussType.STRAIGHT_2M);
        assertThat(pastedTruss.transform().x()).isEqualTo(3.0);
        assertThat(pastedTruss.transform().y()).isEqualTo(-2.0);
        assertThat(pastedTruss.transform().z()).isEqualTo(1.0);
    }

    @Test
    @DisplayName("Should correctly find next free DMX channel block")
    void testFindNextFreeChannel() {
        Fixture f1 = new Fixture(
                1L, "Fix 1", FixtureType.LED_PAR, 0, 1, 8, Transform3D.ZERO, false, false, 25.0
        );
        Fixture f2 = new Fixture(
                2L, "Fix 2", FixtureType.LED_PAR, 0, 9, 8, Transform3D.ZERO, false, false, 25.0
        );
        rigService.addFixture(f1);
        rigService.addFixture(f2);

        int nextFree = rigService.findNextFreeChannel(0, 8);
        assertThat(nextFree).isEqualTo(17);
    }

    @Test
    @DisplayName("Should copy multiple selected fixtures and paste them maintaining relative offsets")
    void testCopyAndPasteMultipleFixturesAtTargetTransform() {
        Fixture f1 = new Fixture(
                1L, "Spot 1", FixtureType.MOVING_HEAD_SPOT, 0, 1, 11,
                new Transform3D(-2.0, -3.5, 0.0, 0, 0, 0), false, false, 15.0
        );
        Fixture f2 = new Fixture(
                2L, "Spot 2", FixtureType.MOVING_HEAD_SPOT, 0, 12, 11,
                new Transform3D(0.0, -3.5, 0.0, 0, 0, 0), false, false, 15.0
        );
        Fixture target = new Fixture(
                3L, "Target Fixture", FixtureType.LED_PAR, 0, 50, 8,
                new Transform3D(10.0, -1.0, 5.0, 0, 0, 0), false, false, 25.0
        );
        rigService.addFixture(f1);
        rigService.addFixture(f2);
        rigService.addFixture(target);

        // 1. Select both f1 and f2
        rigService.setSelectedFixtures(List.of(f1, f2));
        assertThat(rigService.getSelectedFixtures()).containsExactly(f1, f2);

        // 2. Copy selection
        rigService.copySelection();
        assertThat(rigService.hasCopiedItem()).isTrue();
        assertThat(rigService.getCopiedFixtures()).containsExactly(f1, f2);

        // 3. Select target fixture for paste position
        rigService.setSelectedFixture(target);

        // 4. Paste
        java.util.concurrent.atomic.AtomicLong idGen = new java.util.concurrent.atomic.AtomicLong(100);
        boolean pasted = rigService.pasteSelection(idGen::getAndIncrement);
        assertThat(pasted).isTrue();

        // Total fixtures: 3 original + 2 pasted = 5
        List<Fixture> allFixtures = rigService.getActiveProject().getFixtures();
        assertThat(allFixtures).hasSize(5);

        // The pasted fixtures should both be in the current selection
        List<Fixture> pastedSelection = rigService.getSelectedFixtures();
        assertThat(pastedSelection).hasSize(2);

        Fixture p1 = pastedSelection.get(0);
        Fixture p2 = pastedSelection.get(1);

        assertThat(p1.id()).isEqualTo(100L);
        assertThat(p1.name()).isEqualTo("Spot 1 (Copy)");
        // p1 placed at target: (10.0, -1.0, 5.0)
        assertThat(p1.transform().x()).isEqualTo(10.0);
        assertThat(p1.transform().y()).isEqualTo(-1.0);
        assertThat(p1.transform().z()).isEqualTo(5.0);

        assertThat(p2.id()).isEqualTo(101L);
        assertThat(p2.name()).isEqualTo("Spot 2 (Copy)");
        // p2 was 2.0m to the right of p1 -> must be at (12.0, -1.0, 5.0)
        assertThat(p2.transform().x()).isEqualTo(12.0);
        assertThat(p2.transform().y()).isEqualTo(-1.0);
        assertThat(p2.transform().z()).isEqualTo(5.0);

        // Non-overlapping DMX start addresses
        assertThat(p1.startChannel()).isNotEqualTo(p2.startChannel());
        assertThat(p2.startChannel()).isGreaterThanOrEqualTo(p1.startChannel() + p1.channelCount());
    }

    @Test
    @DisplayName("Should toggle fixture selection with toggleFixtureSelection")
    void testToggleFixtureSelection() {
        Fixture f1 = new Fixture(
                1L, "Spot 1", FixtureType.MOVING_HEAD_SPOT, 0, 1, 11,
                Transform3D.ZERO, false, false, 15.0
        );
        Fixture f2 = new Fixture(
                2L, "Spot 2", FixtureType.MOVING_HEAD_SPOT, 0, 12, 11,
                Transform3D.ZERO, false, false, 15.0
        );
        rigService.addFixture(f1);
        rigService.addFixture(f2);
        rigService.clearSelection();

        // 1. Toggle f1 ON
        rigService.toggleFixtureSelection(f1);
        assertThat(rigService.getSelectedFixtures()).containsExactly(f1);
        assertThat(rigService.getSelectedFixture()).isEqualTo(f1);

        // 2. Toggle f2 ON (multi-select)
        rigService.toggleFixtureSelection(f2);
        assertThat(rigService.getSelectedFixtures()).containsExactly(f1, f2);
        assertThat(rigService.getSelectedFixture()).isEqualTo(f2);

        // 3. Toggle f1 OFF
        rigService.toggleFixtureSelection(f1);
        assertThat(rigService.getSelectedFixtures()).containsExactly(f2);
        assertThat(rigService.getSelectedFixture()).isEqualTo(f2);

        // 4. Toggle f2 OFF
        rigService.toggleFixtureSelection(f2);
        assertThat(rigService.getSelectedFixtures()).isEmpty();
        assertThat(rigService.getSelectedFixture()).isNull();
    }

    @Test
    @DisplayName("Should delete all selected fixtures when deleteSelection is called")
    void testDeleteMultipleSelectedFixtures() {
        Fixture f1 = new Fixture(
                1L, "Spot 1", FixtureType.MOVING_HEAD_SPOT, 0, 1, 11,
                Transform3D.ZERO, false, false, 15.0
        );
        Fixture f2 = new Fixture(
                2L, "Spot 2", FixtureType.MOVING_HEAD_SPOT, 0, 12, 11,
                Transform3D.ZERO, false, false, 15.0
        );
        Fixture f3 = new Fixture(
                3L, "Spot 3", FixtureType.MOVING_HEAD_SPOT, 0, 23, 11,
                Transform3D.ZERO, false, false, 15.0
        );
        rigService.addFixture(f1);
        rigService.addFixture(f2);
        rigService.addFixture(f3);

        // Select f1 and f2
        rigService.setSelectedFixtures(List.of(f1, f2));
        boolean deleted = rigService.deleteSelection();

        assertThat(deleted).isTrue();
        assertThat(rigService.getActiveProject().getFixtures()).containsExactly(f3);
        assertThat(rigService.getSelectedFixtures()).isEmpty();
        assertThat(rigService.getSelectedFixture()).isNull();
    }
}
