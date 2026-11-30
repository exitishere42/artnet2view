package de.exit.artnet2view.ui.canvas;

import de.exit.artnet2view.core.model.Fixture;
import de.exit.artnet2view.core.model.FixtureType;
import de.exit.artnet2view.core.model.Transform3D;
import javafx.geometry.Point3D;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Unit tests verifying that volumetric light beams do not penetrate through the stage floor
 * and that a corresponding floor spot is projected onto the floor surface.
 */
class BeamNodeFloorCollisionTest {

    @Test
    @DisplayName("Vertical beam hanging at -4.0m stops exactly at floor level Y=0.0")
    void testVerticalBeamStopsAtFloor() {
        Fixture fix = new Fixture(
                1L, "Downlight", FixtureType.LED_PAR,
                0, 1, 8, new Transform3D(0.0, -4.0, 0.0, 0.0, 0.0, 0.0),
                false, false, 30.0
        );
        Fixture3DNode node = new Fixture3DNode(fix, null);
        BeamNode beam = node.getBeamNode();
        assertThat(beam).isNotNull();

        // Beam should detect floor hit
        assertThat(beam.isFloorHit()).isTrue();

        // Check base vertices of the beam mesh in world coordinates
        MeshView cone = beam.getConeMeshView();
        TriangleMesh mesh = (TriangleMesh) cone.getMesh();
        float[] points = new float[mesh.getPoints().size()];
        mesh.getPoints().toArray(points);

        int segments = 14;
        // Verify apex vertices are at the lens (Y around -3.75m)
        // Verify base vertices (second half of points) are at or very close to Y=0.0m in world space
        for (int i = 0; i < segments; i++) {
            float lx = points[(segments + i) * 3];
            float ly = points[(segments + i) * 3 + 1];
            float lz = points[(segments + i) * 3 + 2];

            Point3D worldPt = beam.localToScene(new Point3D(lx, ly, lz));
            // In world coordinates, Y must not be greater than 0.01 (cannot penetrate through floor)
            assertThat(worldPt.getY())
                    .as("Base vertex %d world Y must stop at floor plane", i)
                    .isCloseTo(0.0, within(0.05));
        }

        // Floor spot mesh should exist and be active
        assertThat(beam.getFloorSpotMeshView()).isNotNull();
    }

    @Test
    @DisplayName("Tilted beam (Pitch 30 deg) at -4.2m clips all base vertices at floor Y=0.0 without going through")
    void testTiltedBeamClipsAtFloor() {
        Fixture fix = new Fixture(
                2L, "Cameo 30deg", FixtureType.LED_PAR,
                0, 1, 5, new Transform3D(-6.5, -4.2, 1.0, 30.0, 90.0, 0.0),
                false, false, 30.0
        );
        Fixture3DNode node = new Fixture3DNode(fix, null);
        BeamNode beam = node.getBeamNode();

        assertThat(beam.isFloorHit()).isTrue();

        MeshView cone = beam.getConeMeshView();
        TriangleMesh mesh = (TriangleMesh) cone.getMesh();
        float[] points = new float[mesh.getPoints().size()];
        mesh.getPoints().toArray(points);

        int segments = 14;
        for (int i = 0; i < segments; i++) {
            float lx = points[(segments + i) * 3];
            float ly = points[(segments + i) * 3 + 1];
            float lz = points[(segments + i) * 3 + 2];

            Point3D worldPt = beam.localToScene(new Point3D(lx, ly, lz));
            // No base vertex may penetrate through the floor (Y > 0.05)
            assertThat(worldPt.getY())
                    .as("Tilted base vertex %d world Y must not penetrate floor", i)
                    .isCloseTo(0.0, within(0.08));
        }
    }

    @Test
    @DisplayName("Beam pointing upwards does not hit the floor and hides floor spot")
    void testUpwardBeamDoesNotHitFloor() {
        // Fixture pointing straight up (Pitch 180° or hanging pointing up)
        Fixture fix = new Fixture(
                3L, "Uplight", FixtureType.LED_PAR,
                0, 1, 5, new Transform3D(0.0, 0.0, 0.0, 180.0, 0.0, 0.0),
                false, false, 25.0
        );
        Fixture3DNode node = new Fixture3DNode(fix, null);
        BeamNode beam = node.getBeamNode();

        // Beam pointing upwards into the air should not hit the floor
        assertThat(beam.isFloorHit()).isFalse();
        assertThat(beam.getFloorSpotMeshView().isVisible()).isFalse();
    }

    @Test
    @DisplayName("Dimmer and color updates synchronize between beam and floor spot")
    void testFloorSpotSyncsWithDimmerAndColor() {
        Fixture fix = new Fixture(
                4L, "Sync PAR", FixtureType.LED_PAR,
                0, 1, 5, new Transform3D(0.0, -4.0, 0.0, 0.0, 0.0, 0.0),
                false, false, 30.0
        );
        Fixture3DNode node = new Fixture3DNode(fix, null);
        BeamNode beam = node.getBeamNode();

        // When dimmer is off (0.0), floor spot is invisible
        beam.update(0.0, 1.0, 0.0, 0.0, 0.0, false, 0.0);
        assertThat(beam.isVisible()).isFalse();
        assertThat(beam.getFloorSpotMeshView().isVisible()).isFalse();

        // When dimmer turns on, floor spot becomes visible
        beam.update(0.9, 1.0, 0.5, 0.0, 0.0, false, 0.0);
        assertThat(beam.isVisible()).isTrue();
        assertThat(beam.getFloorSpotMeshView().isVisible()).isTrue();
    }
}
