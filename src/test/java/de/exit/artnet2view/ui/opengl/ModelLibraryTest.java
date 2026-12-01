package de.exit.artnet2view.ui.opengl;

import de.exit.artnet2view.core.model.Fixture;
import de.exit.artnet2view.core.model.FixtureType;
import de.exit.artnet2view.core.model.Transform3D;
import de.exit.artnet2view.core.model.TrussType;
import org.joml.Vector3f;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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

    @ParameterizedTest
    @CsvSource({
            "Stairville - DuoBlind 200 WW, stairville_duoblind_200_ww.obj",
            "EUROLIGHT - DMX-Gigastrobe, eurolight_dmx_gigastrobe.obj",
            "INVOLIGHT - COBPAR65T, involight_cobpar65t.obj",
            "INVOLIGHT - COBPAR70WH, involight_cobpar70wh.obj",
            "INVOLIGHT - COBPAR90T/BK, involight_cobpar90t_bk.obj",
            "INVOLIGHT - COBPAR100W, involight_cobpar100w.obj",
            "Cameo Flat Pro 7 (L1), cameo_flat_pro_7.obj"
    })
    @DisplayName("Custom QXF fixture names resolve to their dedicated 1:1 OBJ models")
    void customFixturesResolveToDedicatedObjModels(String fixtureName, String expectedObj) {
        Fixture fixture = new Fixture(1L, fixtureName, FixtureType.LED_BAR, 0, 1, 3,
                new Transform3D(0, 0, 0, 0, 0, 0), false, false, 60.0, null);

        assertThat(ModelLibrary.resolveFixtureModelResource(fixture)).isEqualTo(expectedObj);
        assertThat(ModelLibrary.getFixtureModelScale(fixture)).isEqualTo(1.0f);

        ObjLoader.MeshData data = ModelLibrary.loadFixtureMeshData(fixture);
        assertThat(data).isNotNull();
        assertThat(data.vertices().length).isGreaterThan(100);
        assertThat(data.indices().length).isGreaterThan(50);
    }

    @Test
    @DisplayName("COBPAR70WH renders with white body color while other fixtures stay matte black")
    void bodyColorDistinguishesWhiteAndBlackFixtures() {
        Fixture whitePar = new Fixture(1L, "INVOLIGHT - COBPAR70WH", FixtureType.LED_PAR, 0, 1, 2,
                new Transform3D(0, 0, 0, 0, 0, 0), false, false, 60.0, null);
        Fixture blackPar = new Fixture(2L, "INVOLIGHT - COBPAR90T/BK", FixtureType.LED_PAR, 0, 3, 6,
                new Transform3D(0, 0, 0, 0, 0, 0), false, false, 60.0, null);

        Vector3f whiteColor = ModelLibrary.getFixtureBodyColor(whitePar);
        Vector3f blackColor = ModelLibrary.getFixtureBodyColor(blackPar);

        assertThat(whiteColor.x).isGreaterThan(0.8f);
        assertThat(whiteColor.y).isGreaterThan(0.8f);
        assertThat(whiteColor.z).isGreaterThan(0.8f);

        assertThat(blackColor.x).isLessThan(0.25f);
        assertThat(blackColor.y).isLessThan(0.25f);
        assertThat(blackColor.z).isLessThan(0.25f);
    }

    @Test
    @DisplayName("Every fixture type provides non-zero lens top radius and negative lens offset for full-aperture beam")
    void beamOriginParamsMatchFixtureLenses() {
        Fixture cameo = new Fixture(1L, "Cameo Flat Pro 7 (L1)", FixtureType.LED_PAR, 0, 1, 5,
                new Transform3D(0, 0, 0, 0, 0, 0), false, false, 30.0, null);
        Fixture cobPar = new Fixture(2L, "INVOLIGHT - COBPAR70WH (1)", FixtureType.LED_PAR, 0, 6, 2,
                new Transform3D(0, 0, 0, 0, 0, 0), false, false, 60.0, null);
        Fixture movingHead = new Fixture(3L, "UKing ZQ02040", FixtureType.MOVING_HEAD_ZQ02040, 0, 8, 11,
                new Transform3D(0, 0, 0, 0, 0, 0), false, false, 13.0, null);

        ModelLibrary.BeamOriginParams cameoParams = ModelLibrary.getBeamOriginParams(cameo);
        ModelLibrary.BeamOriginParams cobParams = ModelLibrary.getBeamOriginParams(cobPar);
        ModelLibrary.BeamOriginParams mhParams = ModelLibrary.getBeamOriginParams(movingHead);

        assertThat(cameoParams.topRadius()).isGreaterThan(0.08f);
        assertThat(cameoParams.lensOffsetY()).isLessThan(0.0f);

        assertThat(cobParams.topRadius()).isGreaterThan(0.07f);
        assertThat(cobParams.lensOffsetY()).isLessThan(-0.08f);

        assertThat(mhParams.topRadius()).isBetween(0.025f, 0.05f);
        assertThat(mhParams.lensOffsetY()).isLessThan(-0.04f);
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
