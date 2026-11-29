package de.exit.artnet2view.service;

import de.exit.artnet2view.core.model.Fixture;
import de.exit.artnet2view.core.model.FixtureType;
import de.exit.artnet2view.core.model.Transform3D;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.offset;

/**
 * Unit tests verifying batch transformations and property modifications on multiple selected fixtures.
 */
class RigServiceMultiOperationTest {

    private DatabaseService databaseService;
    private RigRepository rigRepository;
    private RigService rigService;
    private Fixture f1;
    private Fixture f2;
    private Fixture f3;

    @BeforeEach
    void setUp() {
        this.databaseService = new DatabaseService("jdbc:h2:mem:multi_op_test_" + System.nanoTime() + ";DB_CLOSE_DELAY=-1");
        this.rigRepository = new RigRepository(databaseService);
        this.rigService = new RigService(rigRepository);
        rigService.getActiveProject().clearAll();

        f1 = new Fixture(
                1L, "Spot 1", FixtureType.MOVING_HEAD_SPOT, 0, 1, 16,
                new Transform3D(-2.0, 3.0, 0.0, 0.0, 0.0, 0.0),
                false, false, 15.0, null
        );

        f2 = new Fixture(
                2L, "Spot 2", FixtureType.MOVING_HEAD_SPOT, 0, 17, 16,
                new Transform3D(0.0, 3.0, 0.0, 10.0, 20.0, 0.0),
                false, false, 15.0, null
        );

        f3 = new Fixture(
                3L, "Spot 3", FixtureType.LED_PAR, 0, 33, 16,
                new Transform3D(2.0, 3.0, 0.0, 0.0, 0.0, 0.0),
                false, false, 25.0, null
        );

        rigService.addFixture(f1);
        rigService.addFixture(f2);
        rigService.addFixture(f3);
    }

    @AfterEach
    void tearDown() {
        if (databaseService != null) {
            databaseService.close();
        }
    }

    @Test
    @DisplayName("Should translate all selected fixtures by relative 3D delta while leaving others untouched")
    void shouldTranslateAllSelectedFixturesByDelta() {
        // Select f1 and f2
        rigService.setSelectedFixtures(List.of(f1, f2));

        rigService.translateSelectedFixtures(1.5, -0.5, 2.0);

        List<Fixture> fixtures = rigService.getActiveProject().getFixtures();
        Fixture updatedF1 = fixtures.stream().filter(f -> f.id().equals(1L)).findFirst().orElseThrow();
        Fixture updatedF2 = fixtures.stream().filter(f -> f.id().equals(2L)).findFirst().orElseThrow();
        Fixture updatedF3 = fixtures.stream().filter(f -> f.id().equals(3L)).findFirst().orElseThrow();

        // f1: (-2.0, 3.0, 0.0) + (1.5, -0.5, 2.0) = (-0.5, 2.5, 2.0)
        assertThat(updatedF1.transform().x()).isCloseTo(-0.5, offset(0.001));
        assertThat(updatedF1.transform().y()).isCloseTo(2.5, offset(0.001));
        assertThat(updatedF1.transform().z()).isCloseTo(2.0, offset(0.001));

        // f2: (0.0, 3.0, 0.0) + (1.5, -0.5, 2.0) = (1.5, 2.5, 2.0)
        assertThat(updatedF2.transform().x()).isCloseTo(1.5, offset(0.001));
        assertThat(updatedF2.transform().y()).isCloseTo(2.5, offset(0.001));
        assertThat(updatedF2.transform().z()).isCloseTo(2.0, offset(0.001));

        // f3 was not selected -> untouched
        assertThat(updatedF3.transform().x()).isCloseTo(2.0, offset(0.001));
        assertThat(updatedF3.transform().y()).isCloseTo(3.0, offset(0.001));
        assertThat(updatedF3.transform().z()).isCloseTo(0.0, offset(0.001));
    }

    @Test
    @DisplayName("Should set rotation synchronously on all selected fixtures")
    void shouldSetRotationOnAllSelectedFixtures() {
        rigService.setSelectedFixtures(List.of(f1, f2));

        rigService.setSelectedFixturesRotation(90.0, 45.0, 0.0);

        List<Fixture> fixtures = rigService.getActiveProject().getFixtures();
        Fixture updatedF1 = fixtures.stream().filter(f -> f.id().equals(1L)).findFirst().orElseThrow();
        Fixture updatedF2 = fixtures.stream().filter(f -> f.id().equals(2L)).findFirst().orElseThrow();
        Fixture updatedF3 = fixtures.stream().filter(f -> f.id().equals(3L)).findFirst().orElseThrow();

        assertThat(updatedF1.transform().pitch()).isCloseTo(90.0, offset(0.001));
        assertThat(updatedF1.transform().yaw()).isCloseTo(45.0, offset(0.001));
        assertThat(updatedF1.transform().roll()).isCloseTo(0.0, offset(0.001));

        assertThat(updatedF2.transform().pitch()).isCloseTo(90.0, offset(0.001));
        assertThat(updatedF2.transform().yaw()).isCloseTo(45.0, offset(0.001));
        assertThat(updatedF2.transform().roll()).isCloseTo(0.0, offset(0.001));

        // f3 retains original rotation
        assertThat(updatedF3.transform().pitch()).isCloseTo(0.0, offset(0.001));
    }

    @Test
    @DisplayName("Should update universe across all selected fixtures")
    void shouldUpdateUniverseForSelectedFixtures() {
        rigService.setSelectedFixtures(List.of(f1, f3));

        rigService.setSelectedFixturesUniverse(2);

        List<Fixture> fixtures = rigService.getActiveProject().getFixtures();
        Fixture updatedF1 = fixtures.stream().filter(f -> f.id().equals(1L)).findFirst().orElseThrow();
        Fixture updatedF2 = fixtures.stream().filter(f -> f.id().equals(2L)).findFirst().orElseThrow();
        Fixture updatedF3 = fixtures.stream().filter(f -> f.id().equals(3L)).findFirst().orElseThrow();

        assertThat(updatedF1.universe()).isEqualTo(2);
        assertThat(updatedF2.universe()).isEqualTo(0); // untouched
        assertThat(updatedF3.universe()).isEqualTo(2);
    }

    @Test
    @DisplayName("Should update pan and tilt invert flags on selected fixtures")
    void shouldUpdateInvertFlagsForSelectedFixtures() {
        rigService.setSelectedFixtures(List.of(f1, f2));

        rigService.setSelectedFixturesInvert(true, false);

        List<Fixture> fixtures = rigService.getActiveProject().getFixtures();
        Fixture updatedF1 = fixtures.stream().filter(f -> f.id().equals(1L)).findFirst().orElseThrow();
        Fixture updatedF2 = fixtures.stream().filter(f -> f.id().equals(2L)).findFirst().orElseThrow();

        assertThat(updatedF1.panInvert()).isTrue();
        assertThat(updatedF1.tiltInvert()).isFalse();

        assertThat(updatedF2.panInvert()).isTrue();
        assertThat(updatedF2.tiltInvert()).isFalse();

        rigService.setSelectedFixturesInvert(null, true);
        fixtures = rigService.getActiveProject().getFixtures();
        updatedF1 = fixtures.stream().filter(f -> f.id().equals(1L)).findFirst().orElseThrow();
        assertThat(updatedF1.panInvert()).isTrue(); // preserved
        assertThat(updatedF1.tiltInvert()).isTrue(); // updated
    }
}
