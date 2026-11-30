package de.exit.artnet2view.ui.opengl;

import org.joml.Vector3f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Lightweight, zero-dependency Wavefront OBJ 3D model loader.
 * Parses vertex coordinates, normals, and triangulates polygons into a GPU-ready {@link MeshData}.
 */
public final class ObjLoader {

    private static final Logger log = LoggerFactory.getLogger(ObjLoader.class);

    private ObjLoader() {
    }

    /**
     * Interleaved vertex buffer and index buffer ready for OpenGL upload.
     *
     * @param vertices interleaved positions (3f) and normals (3f)
     * @param indices index buffer
     */
    public record MeshData(float[] vertices, int[] indices) {
        /**
         * Creates an OpenGL {@link Mesh} from this data.
         * Must be called on an active OpenGL context thread.
         *
         * @return new OpenGL mesh
         */
        public Mesh createMesh() {
            return new Mesh(vertices, indices);
        }
    }

    /**
     * Loads a 3D model from an input stream.
     *
     * @param in input stream of .obj file
     * @return parsed mesh data
     * @throws IOException on I/O error
     */
    public static MeshData loadFromStream(InputStream in) throws IOException {
        if (in == null) {
            throw new IllegalArgumentException("InputStream must not be null");
        }

        List<Vector3f> positions = new ArrayList<>();
        List<Vector3f> normals = new ArrayList<>();

        List<Float> outVertices = new ArrayList<>();
        List<Integer> outIndices = new ArrayList<>();
        Map<String, Integer> vertexCache = new HashMap<>();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }

                String[] tokens = line.split("\\s+");
                if (tokens.length < 2) {
                    continue;
                }

                switch (tokens[0]) {
                    case "v" -> {
                        if (tokens.length >= 4) {
                            float x = Float.parseFloat(tokens[1]);
                            float y = Float.parseFloat(tokens[2]);
                            float z = Float.parseFloat(tokens[3]);
                            positions.add(new Vector3f(x, y, z));
                        }
                    }
                    case "vn" -> {
                        if (tokens.length >= 4) {
                            float x = Float.parseFloat(tokens[1]);
                            float y = Float.parseFloat(tokens[2]);
                            float z = Float.parseFloat(tokens[3]);
                            Vector3f n = new Vector3f(x, y, z).normalize();
                            normals.add(n);
                        }
                    }
                    case "f" -> {
                        if (tokens.length >= 4) {
                            // Triangle or Polygon: fan triangulation (0, i, i+1)
                            int polyCount = tokens.length - 1;
                            int[] faceVertexIndices = new int[polyCount];

                            for (int i = 0; i < polyCount; i++) {
                                faceVertexIndices[i] = processFaceVertex(
                                        tokens[i + 1], positions, normals, outVertices, vertexCache
                                );
                            }

                            for (int i = 1; i < polyCount - 1; i++) {
                                outIndices.add(faceVertexIndices[0]);
                                outIndices.add(faceVertexIndices[i]);
                                outIndices.add(faceVertexIndices[i + 1]);
                            }
                        }
                    }
                }
            }
        }

        // If no normals were present in OBJ file, compute face normals
        if (normals.isEmpty() && !outIndices.isEmpty()) {
            computeFaceNormals(outVertices, outIndices);
        }

        float[] vArr = new float[outVertices.size()];
        for (int i = 0; i < outVertices.size(); i++) {
            vArr[i] = outVertices.get(i);
        }

        int[] iArr = new int[outIndices.size()];
        for (int i = 0; i < outIndices.size(); i++) {
            iArr[i] = outIndices.get(i);
        }

        return new MeshData(vArr, iArr);
    }

    private static int processFaceVertex(
            String token,
            List<Vector3f> positions,
            List<Vector3f> normals,
            List<Float> outVertices,
            Map<String, Integer> cache
    ) {
        Integer cached = cache.get(token);
        if (cached != null) {
            return cached;
        }

        String[] parts = token.split("/");
        int vIdx = Integer.parseInt(parts[0]);
        if (vIdx < 0) {
            vIdx = positions.size() + vIdx; // Negative relative index
        } else {
            vIdx -= 1; // 1-based to 0-based
        }

        Vector3f pos = (vIdx >= 0 && vIdx < positions.size()) ? positions.get(vIdx) : new Vector3f(0.0f);

        Vector3f norm = new Vector3f(0.0f, 1.0f, 0.0f);
        if (parts.length >= 3 && !parts[2].isEmpty()) {
            int vnIdx = Integer.parseInt(parts[2]);
            if (vnIdx < 0) {
                vnIdx = normals.size() + vnIdx;
            } else {
                vnIdx -= 1;
            }
            if (vnIdx >= 0 && vnIdx < normals.size()) {
                norm = normals.get(vnIdx);
            }
        }

        int newIndex = outVertices.size() / 6;

        outVertices.add(pos.x);
        outVertices.add(pos.y);
        outVertices.add(pos.z);
        outVertices.add(norm.x);
        outVertices.add(norm.y);
        outVertices.add(norm.z);

        cache.put(token, newIndex);
        return newIndex;
    }

    private static void computeFaceNormals(List<Float> vertices, List<Integer> indices) {
        // Accumulate normals per vertex
        Vector3f[] tempNormals = new Vector3f[vertices.size() / 6];
        for (int i = 0; i < tempNormals.length; i++) {
            tempNormals[i] = new Vector3f();
        }

        for (int i = 0; i < indices.size(); i += 3) {
            int i0 = indices.get(i);
            int i1 = indices.get(i + 1);
            int i2 = indices.get(i + 2);

            Vector3f p0 = new Vector3f(vertices.get(i0 * 6), vertices.get(i0 * 6 + 1), vertices.get(i0 * 6 + 2));
            Vector3f p1 = new Vector3f(vertices.get(i1 * 6), vertices.get(i1 * 6 + 1), vertices.get(i1 * 6 + 2));
            Vector3f p2 = new Vector3f(vertices.get(i2 * 6), vertices.get(i2 * 6 + 1), vertices.get(i2 * 6 + 2));

            Vector3f edge1 = new Vector3f(p1).sub(p0);
            Vector3f edge2 = new Vector3f(p2).sub(p0);
            Vector3f faceNormal = new Vector3f(edge1).cross(edge2);
            if (faceNormal.lengthSquared() > 0.00001f) {
                faceNormal.normalize();
                tempNormals[i0].add(faceNormal);
                tempNormals[i1].add(faceNormal);
                tempNormals[i2].add(faceNormal);
            }
        }

        for (int i = 0; i < tempNormals.length; i++) {
            Vector3f n = tempNormals[i];
            if (n.lengthSquared() > 0.00001f) {
                n.normalize();
            } else {
                n.set(0.0f, 1.0f, 0.0f);
            }
            vertices.set(i * 6 + 3, n.x);
            vertices.set(i * 6 + 4, n.y);
            vertices.set(i * 6 + 5, n.z);
        }
    }
}
