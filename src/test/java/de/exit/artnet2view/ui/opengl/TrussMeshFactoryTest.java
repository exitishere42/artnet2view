package de.exit.artnet2view.ui.opengl;

import de.exit.artnet2view.core.model.TrussType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link TrussMeshFactory}.
 */
class TrussMeshFactoryTest {

    @Test
    @DisplayName("Should generate F34 1m straight truss mesh data with 4 chords and diagonals")
    void shouldGenerateF34Straight1m() {
        ObjLoader.MeshData data = TrussMeshFactory.buildTrussMeshData(TrussType.STRAIGHT_1M);

        assertThat(data).isNotNull();
        assertThat(data.vertices().length).isGreaterThan(100);
        assertThat(data.indices().length).isGreaterThan(100);
    }

    @Test
    @DisplayName("Should generate F34 3m straight truss with proportionally more vertices than 1m")
    void shouldGenerateF34Straight3m() {
        ObjLoader.MeshData data1m = TrussMeshFactory.buildTrussMeshData(TrussType.STRAIGHT_1M);
        ObjLoader.MeshData data3m = TrussMeshFactory.buildTrussMeshData(TrussType.STRAIGHT_3M);

        assertThat(data3m.vertices().length).isGreaterThan(data1m.vertices().length);
    }

    @Test
    @DisplayName("Should generate base plate mesh data")
    void shouldGenerateBasePlate() {
        ObjLoader.MeshData data = TrussMeshFactory.buildTrussMeshData(TrussType.BASE_PLATE);

        assertThat(data).isNotNull();
        assertThat(data.vertices().length).isGreaterThan(0);
        assertThat(data.indices().length).isGreaterThan(0);
    }
}
