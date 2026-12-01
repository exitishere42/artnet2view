package de.exit.artnet2view.ui.opengl;

import java.util.ArrayList;
import java.util.List;

/**
 * Factory creating standard geometric meshes (cubes, cylinders, stage floor, cones)
 * for the OpenGL stage visualizer.
 */
public final class PrimitiveMeshFactory {

    private PrimitiveMeshFactory() {
    }

    /**
     * Creates a rectangular stage floor mesh in the XZ plane with normal pointing up (+Y).
     *
     * @param width size along X axis
     * @param depth size along Z axis
     * @return indexed floor mesh
     */
    public static Mesh createStageFloor(float width, float depth) {
        float hx = width / 2.0f;
        float hz = depth / 2.0f;
        float y = 0.0f;

        // 4 vertices (pos.x, pos.y, pos.z, norm.x, norm.y, norm.z)
        float[] vertices = new float[] {
                -hx, y, -hz,  0.0f, 1.0f, 0.0f,
                 hx, y, -hz,  0.0f, 1.0f, 0.0f,
                 hx, y,  hz,  0.0f, 1.0f, 0.0f,
                -hx, y,  hz,  0.0f, 1.0f, 0.0f,
        };

        int[] indices = new int[] {
                0, 1, 2,
                0, 2, 3
        };

        return new Mesh(vertices, indices);
    }

    /**
     * Creates a unit cube centered at origin with side length 1.0.
     *
     * @return indexed cube mesh
     */
    public static Mesh createCube() {
        float[] vertices = new float[] {
                // Front face (norm: 0, 0, 1)
                -0.5f, -0.5f,  0.5f,  0.0f, 0.0f, 1.0f,
                 0.5f, -0.5f,  0.5f,  0.0f, 0.0f, 1.0f,
                 0.5f,  0.5f,  0.5f,  0.0f, 0.0f, 1.0f,
                -0.5f,  0.5f,  0.5f,  0.0f, 0.0f, 1.0f,
                // Back face (norm: 0, 0, -1)
                -0.5f, -0.5f, -0.5f,  0.0f, 0.0f, -1.0f,
                -0.5f,  0.5f, -0.5f,  0.0f, 0.0f, -1.0f,
                 0.5f,  0.5f, -0.5f,  0.0f, 0.0f, -1.0f,
                 0.5f, -0.5f, -0.5f,  0.0f, 0.0f, -1.0f,
                // Top face (norm: 0, 1, 0)
                -0.5f,  0.5f, -0.5f,  0.0f, 1.0f, 0.0f,
                -0.5f,  0.5f,  0.5f,  0.0f, 1.0f, 0.0f,
                 0.5f,  0.5f,  0.5f,  0.0f, 1.0f, 0.0f,
                 0.5f,  0.5f, -0.5f,  0.0f, 1.0f, 0.0f,
                // Bottom face (norm: 0, -1, 0)
                -0.5f, -0.5f, -0.5f,  0.0f, -1.0f, 0.0f,
                 0.5f, -0.5f, -0.5f,  0.0f, -1.0f, 0.0f,
                 0.5f, -0.5f,  0.5f,  0.0f, -1.0f, 0.0f,
                -0.5f, -0.5f,  0.5f,  0.0f, -1.0f, 0.0f,
                // Right face (norm: 1, 0, 0)
                 0.5f, -0.5f, -0.5f,  1.0f, 0.0f, 0.0f,
                 0.5f,  0.5f, -0.5f,  1.0f, 0.0f, 0.0f,
                 0.5f,  0.5f,  0.5f,  1.0f, 0.0f, 0.0f,
                 0.5f, -0.5f,  0.5f,  1.0f, 0.0f, 0.0f,
                // Left face (norm: -1, 0, 0)
                -0.5f, -0.5f, -0.5f, -1.0f, 0.0f, 0.0f,
                -0.5f, -0.5f,  0.5f, -1.0f, 0.0f, 0.0f,
                -0.5f,  0.5f,  0.5f, -1.0f, 0.0f, 0.0f,
                -0.5f,  0.5f, -0.5f, -1.0f, 0.0f, 0.0f,
        };

        int[] indices = new int[] {
                0, 1, 2,  0, 2, 3,       // Front
                4, 5, 6,  4, 6, 7,       // Back
                8, 9, 10,  8, 10, 11,    // Top
                12, 13, 14, 12, 14, 15,  // Bottom
                16, 17, 18, 16, 18, 19,  // Right
                20, 21, 22, 20, 22, 23   // Left
        };

        return new Mesh(vertices, indices);
    }

    /**
     * Creates a unit volumetric light frustum cylinder from {@code y = 0.0} (lens plane)
     * to {@code y = -1.0} (floor plane) with unit radius {@code 1.0} at both ends.
     * The beam vertex shader scales the top and bottom radii dynamically per fixture.
     *
     * @param segments radial subdivision count (e.g. 36)
     * @return indexed light frustum mesh
     */
    public static Mesh createLightFrustum(int segments) {
        List<Float> vList = new ArrayList<>();
        List<Integer> iList = new ArrayList<>();

        float angleStep = (float) (2.0 * Math.PI / segments);

        // Top ring (y = 0.0, indices 0 .. segments-1)
        for (int i = 0; i < segments; i++) {
            float angle = i * angleStep;
            float nx = (float) Math.cos(angle);
            float nz = (float) Math.sin(angle);
            vList.add(nx); vList.add(0.0f); vList.add(nz);
            vList.add(nx); vList.add(0.15f); vList.add(nz);
        }

        // Bottom ring (y = -1.0, indices segments .. 2*segments-1)
        for (int i = 0; i < segments; i++) {
            float angle = i * angleStep;
            float nx = (float) Math.cos(angle);
            float nz = (float) Math.sin(angle);
            vList.add(nx); vList.add(-1.0f); vList.add(nz);
            vList.add(nx); vList.add(0.15f); vList.add(nz);
        }

        // Side quads connecting top ring to bottom ring
        for (int i = 0; i < segments; i++) {
            int next = (i + 1) % segments;
            int topCurr = i;
            int topNext = next;
            int botCurr = segments + i;
            int botNext = segments + next;

            iList.add(topCurr);
            iList.add(botCurr);
            iList.add(botNext);

            iList.add(topCurr);
            iList.add(botNext);
            iList.add(topNext);
        }

        float[] vertices = new float[vList.size()];
        for (int i = 0; i < vList.size(); i++) {
            vertices[i] = vList.get(i);
        }

        int[] indices = new int[iList.size()];
        for (int i = 0; i < iList.size(); i++) {
            indices[i] = iList.get(i);
        }

        return new Mesh(vertices, indices);
    }

    /**
     * Creates a volumetric light cone mesh with apex at (0, 0, 0) extending downwards along -Y.
     *
     * @param segments radial subdivision count (e.g. 32)
     * @param baseRadius radius of beam base at length 1.0
     * @param length unit length along -Y
     * @return indexed light cone mesh
     */
    public static Mesh createLightCone(int segments, float baseRadius, float length) {
        List<Float> vList = new ArrayList<>();
        List<Integer> iList = new ArrayList<>();

        // Apex vertex (index 0)
        vList.add(0.0f); vList.add(0.0f); vList.add(0.0f);
        vList.add(0.0f); vList.add(1.0f); vList.add(0.0f); // Normal pointing up

        // Base ring vertices (indices 1 .. segments)
        float angleStep = (float) (2.0 * Math.PI / segments);
        for (int i = 0; i < segments; i++) {
            float angle = i * angleStep;
            float x = (float) Math.cos(angle) * baseRadius;
            float z = (float) Math.sin(angle) * baseRadius;
            float y = -length;

            vList.add(x); vList.add(y); vList.add(z);
            // Normal roughly outward
            float nx = (float) Math.cos(angle);
            float nz = (float) Math.sin(angle);
            vList.add(nx); vList.add(0.2f); vList.add(nz);
        }

        // Side triangles connecting apex to base ring
        for (int i = 0; i < segments; i++) {
            int current = 1 + i;
            int next = 1 + ((i + 1) % segments);
            iList.add(0);
            iList.add(current);
            iList.add(next);
        }

        // Base cap center vertex
        int baseCenterIndex = 1 + segments;
        vList.add(0.0f); vList.add(-length); vList.add(0.0f);
        vList.add(0.0f); vList.add(-1.0f); vList.add(0.0f);

        // Base cap triangles
        for (int i = 0; i < segments; i++) {
            int current = 1 + i;
            int next = 1 + ((i + 1) % segments);
            iList.add(baseCenterIndex);
            iList.add(next);
            iList.add(current);
        }

        float[] vertices = new float[vList.size()];
        for (int i = 0; i < vList.size(); i++) {
            vertices[i] = vList.get(i);
        }

        int[] indices = new int[iList.size()];
        for (int i = 0; i < iList.size(); i++) {
            indices[i] = iList.get(i);
        }

        return new Mesh(vertices, indices);
    }

    /**
     * Creates a circular disc mesh in XZ plane for floor light spots.
     *
     * @param segments radial resolution
     * @param radius unit radius
     * @return indexed disc mesh
     */
    public static Mesh createCircleDisc(int segments, float radius) {
        List<Float> vList = new ArrayList<>();
        List<Integer> iList = new ArrayList<>();

        // Center vertex (index 0)
        vList.add(0.0f); vList.add(0.01f); vList.add(0.0f); // slight offset above floor
        vList.add(0.0f); vList.add(1.0f); vList.add(0.0f);

        float angleStep = (float) (2.0 * Math.PI / segments);
        for (int i = 0; i < segments; i++) {
            float angle = i * angleStep;
            float x = (float) Math.cos(angle) * radius;
            float z = (float) Math.sin(angle) * radius;

            vList.add(x); vList.add(0.01f); vList.add(z);
            vList.add(0.0f); vList.add(1.0f); vList.add(0.0f);
        }

        for (int i = 0; i < segments; i++) {
            int current = 1 + i;
            int next = 1 + ((i + 1) % segments);
            iList.add(0);
            iList.add(current);
            iList.add(next);
        }

        float[] vertices = new float[vList.size()];
        for (int i = 0; i < vList.size(); i++) {
            vertices[i] = vList.get(i);
        }

        int[] indices = new int[iList.size()];
        for (int i = 0; i < iList.size(); i++) {
            indices[i] = iList.get(i);
        }

        return new Mesh(vertices, indices);
    }
}
