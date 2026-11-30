package de.exit.artnet2view.ui.opengl;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ObjLoader}.
 */
class ObjLoaderTest {

    @Test
    @DisplayName("Should parse basic OBJ with positions, normals, and triangulated faces")
    void shouldParseBasicObj() throws IOException {
        String objContent = """
                # Simple Triangle OBJ
                v 0.0 0.0 0.0
                v 1.0 0.0 0.0
                v 0.5 1.0 0.0
                vn 0.0 0.0 1.0
                f 1//1 2//1 3//1
                """;

        ObjLoader.MeshData data = ObjLoader.loadFromStream(
                new ByteArrayInputStream(objContent.getBytes(StandardCharsets.UTF_8))
        );

        assertThat(data).isNotNull();
        assertThat(data.indices()).containsExactly(0, 1, 2);
        // Each vertex has 6 floats: x, y, z, nx, ny, nz
        assertThat(data.vertices()).hasSize(18);
        // First vertex
        assertThat(data.vertices()[0]).isEqualTo(0.0f);
        assertThat(data.vertices()[1]).isEqualTo(0.0f);
        assertThat(data.vertices()[2]).isEqualTo(0.0f);
        assertThat(data.vertices()[3]).isEqualTo(0.0f);
        assertThat(data.vertices()[4]).isEqualTo(0.0f);
        assertThat(data.vertices()[5]).isEqualTo(1.0f);
    }

    @Test
    @DisplayName("Should triangulate quad faces automatically")
    void shouldTriangulateQuadFaces() throws IOException {
        String objContent = """
                v 0.0 0.0 0.0
                v 1.0 0.0 0.0
                v 1.0 1.0 0.0
                v 0.0 1.0 0.0
                vn 0.0 0.0 1.0
                f 1//1 2//1 3//1 4//1
                """;

        ObjLoader.MeshData data = ObjLoader.loadFromStream(
                new ByteArrayInputStream(objContent.getBytes(StandardCharsets.UTF_8))
        );

        // Quad produces 2 triangles = 6 indices
        assertThat(data.indices()).hasSize(6);
        assertThat(data.indices()).containsExactly(0, 1, 2, 0, 2, 3);
    }

    @Test
    @DisplayName("Should compute face normals when normals are omitted in OBJ")
    void shouldComputeFaceNormalsWhenOmitted() throws IOException {
        String objContent = """
                v 0.0 0.0 0.0
                v 2.0 0.0 0.0
                v 0.0 2.0 0.0
                f 1 2 3
                """;

        ObjLoader.MeshData data = ObjLoader.loadFromStream(
                new ByteArrayInputStream(objContent.getBytes(StandardCharsets.UTF_8))
        );

        assertThat(data.indices()).containsExactly(0, 1, 2);
        // Computed normal for triangle in XY plane pointing towards +Z: (0, 0, 1)
        float nz = data.vertices()[5];
        assertThat(nz).isGreaterThan(0.99f);
    }
}
