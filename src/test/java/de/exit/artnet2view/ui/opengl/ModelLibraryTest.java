package de.exit.artnet2view.ui.opengl;

import de.exit.artnet2view.core.model.FixtureType;
import de.exit.artnet2view.core.model.TrussType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ModelLibrary} OBJ resource loading and 3-point truss support.
 */
class ModelLibraryTest {

    @ParameterizedTest
    @EnumSource(TrussType.class)
    @DisplayName("Every TrussType should produce non-empty valid MeshData")
    void allTrussTypesLoadValidMeshData(TrussType type) {
        ObjLoader.MeshData data = ModelLibrary.loadTrussMeshData(type);

        assertThat(data).isNotNull();
        assertThat(data.vertices().length).isGreaterThan(0);
        assertThat(data.indices().length).isGreaterThan(0);
        assertThat(data.vertices().length % 6).isZero();
        assertThat(data.indices().length % 3).isZero();
    }

    @Test
    @DisplayName("Three-point truss types should be marked as three-point")
    void threePointTrussFlagIsAccurate() {
        assertThat(TrussType.TRI_STRAIGHT_1M.isThreePoint()).isTrue();
        assertThat(TrussType.TRI_STRAIGHT_2M.isThreePoint()).isTrue();
        assertThat(TrussType.TRI_STRAIGHT_3M.isThreePoint()).isTrue();
        assertThat(TrussType.TRI_CORNER_90.isThreePoint()).isTrue();

        assertThat(TrussType.STRAIGHT_1M.isThreePoint()).isFalse();
        assertThat(TrussType.STRAIGHT_2M.isThreePoint()).isFalse();
        assertThat(TrussType.STRAIGHT_3M.isThreePoint()).isFalse();
        assertThat(TrussType.CORNER_90.isThreePoint()).isFalse();
        assertThat(TrussType.T_JOINT.isThreePoint()).isFalse();
        assertThat(TrussType.BASE_PLATE.isThreePoint()).isFalse();
    }

    @Test
    @DisplayName("LED_PAR fixture type loads Cameo Flat Pro 7 OBJ mesh at 1:1 meter scale")
    void ledParLoadsCameoFlatPro7Obj() {
        ObjLoader.MeshData data = ModelLibrary.loadFixtureMeshData(FixtureType.LED_PAR);

        assertThat(data).isNotNull();
        assertThat(data.vertices().length).isGreaterThan(600);
        assertThat(data.indices().length).isGreaterThan(300);
        assertThat(ModelLibrary.getFixtureModelScale(FixtureType.LED_PAR)).isEqualTo(1.0f);
    }

    @Test
    @DisplayName("Moving heads load 3-part U'King ZQ02040 OBJ meshes (base, yoke, head) at 1:1 meter scale")
    void movingHeadsLoadUKingZq02040ThreePartObj() {
        ObjLoader.MeshData base = ModelLibrary.loadMovingHeadBaseData();
        ObjLoader.MeshData yoke = ModelLibrary.loadMovingHeadYokeData();
        ObjLoader.MeshData head = ModelLibrary.loadMovingHeadHeadData();

        assertThat(base).isNotNull();
        assertThat(base.vertices().length).isGreaterThan(100);
        assertThat(base.indices().length).isGreaterThan(50);

        assertThat(yoke).isNotNull();
        assertThat(yoke.vertices().length).isGreaterThan(100);
        assertThat(yoke.indices().length).isGreaterThan(50);

        assertThat(head).isNotNull();
        assertThat(head.vertices().length).isGreaterThan(100);
        assertThat(head.indices().length).isGreaterThan(50);

        assertThat(ModelLibrary.getFixtureModelScale(FixtureType.MOVING_HEAD_SPOT)).isEqualTo(1.0f);
        assertThat(ModelLibrary.getFixtureModelScale(FixtureType.MOVING_HEAD_ZQ02040)).isEqualTo(1.0f);
        assertThat(ModelLibrary.getFixtureModelScale(FixtureType.MOVING_HEAD_ZQ02040_13CH)).isEqualTo(1.0f);
    }

    @Test
    @DisplayName("Unmodeled fixture types fall back to unit cube with 0.32m scale")
    void unmodeledFixturesFallbackToScaledCube() {
        ObjLoader.MeshData data = ModelLibrary.loadFixtureMeshData(FixtureType.LED_BAR);

        assertThat(data).isNotNull();
        assertThat(data.vertices().length).isGreaterThan(0);
        assertThat(ModelLibrary.getFixtureModelScale(FixtureType.LED_BAR)).isEqualTo(0.32f);
    }
}
