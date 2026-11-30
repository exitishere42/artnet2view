package de.exit.artnet2view.ui.opengl;

import de.exit.artnet2view.core.model.TrussType;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Procedural generator for standard Eurotruss / Global Truss F34 aluminum 4-point truss 3D meshes.
 * Generates accurate geometry with 4 longitudinal chords, diagonal lattice bracings, and coupler end-plates.
 */
public final class TrussMeshFactory {

    private static final int CHORD_SIDES = 8;
    private static final int BRACE_SIDES = 6;
    private static final double CHORD_OFFSET = 0.145; // 290mm square F34 center-to-center
    private static final double MAIN_CHORD_RADIUS = 0.025; // 50mm chord tube
    private static final double BRACE_RADIUS = 0.010; // 20mm brace tube

    private TrussMeshFactory() {
    }

    /**
     * Builds OpenGL mesh data (vertices and indices) for the given truss type.
     *
     * @param type truss element type
     * @return mesh data ready for GPU upload or testing
     */
    public static ObjLoader.MeshData buildTrussMeshData(TrussType type) {
        MeshAccumulator acc = new MeshAccumulator();

        if (type == TrussType.BASE_PLATE) {
            acc.addBox(0, 0, 0, 0.8, 0.02, 0.8);
            return acc.toMeshData();
        }

        if (type == TrussType.CORNER_90) {
            // L-Corner 0.5m x 0.5m
            buildStraightTruss(acc, 0.5, true);
            return acc.toMeshData();
        }

        double length = type.getLengthMeters();
        buildStraightTruss(acc, length, false);
        return acc.toMeshData();
    }

    private static void buildStraightTruss(MeshAccumulator acc, double length, boolean isCorner) {
        double halfLen = length / 2.0;

        // 1. 4 Main Chords along X axis
        for (double dy : new double[]{-CHORD_OFFSET, CHORD_OFFSET}) {
            for (double dz : new double[]{-CHORD_OFFSET, CHORD_OFFSET}) {
                acc.addCylinder(-halfLen, dy, dz, halfLen, dy, dz, MAIN_CHORD_RADIUS, CHORD_SIDES);
            }
        }

        // 2. Diagonals (Bracings) along the 4 outer faces
        double bracingStep = 0.29;
        int steps = Math.max(1, (int) (length / bracingStep));
        for (int i = 0; i < steps; i++) {
            double x0 = -halfLen + (i * bracingStep);
            double x1 = Math.min(halfLen, x0 + bracingStep);
            boolean even = (i % 2 == 0);

            // Top & Bottom faces
            for (double dy : new double[]{-CHORD_OFFSET, CHORD_OFFSET}) {
                double zA = even ? -CHORD_OFFSET : CHORD_OFFSET;
                double zB = even ? CHORD_OFFSET : -CHORD_OFFSET;
                acc.addCylinder(x0, dy, zA, x1, dy, zB, BRACE_RADIUS, BRACE_SIDES);
            }

            // Front & Back faces
            for (double dz : new double[]{-CHORD_OFFSET, CHORD_OFFSET}) {
                double yA = even ? -CHORD_OFFSET : CHORD_OFFSET;
                double yB = even ? CHORD_OFFSET : -CHORD_OFFSET;
                acc.addCylinder(x0, yA, dz, x1, yB, dz, BRACE_RADIUS, BRACE_SIDES);
            }
        }

        // 3. End Coupler Plates
        double couplerSize = CHORD_OFFSET * 2 + 0.04;
        for (double endX : new double[]{-halfLen, halfLen}) {
            acc.addBox(endX, 0, 0, 0.012, couplerSize, couplerSize);
        }
    }

    /**
     * Accumulates cylinders and boxes with positions and normals.
     */
    private static class MeshAccumulator {
        private final List<Float> vertices = new ArrayList<>();
        private final List<Integer> indices = new ArrayList<>();

        void addBox(double cx, double cy, double cz, double wx, double wy, double wz) {
            float hx = (float) (wx / 2.0);
            float hy = (float) (wy / 2.0);
            float hz = (float) (wz / 2.0);
            float ox = (float) cx;
            float oy = (float) cy;
            float oz = (float) cz;

            // Front face (+Z)
            addQuad(ox - hx, oy - hy, oz + hz,  ox + hx, oy - hy, oz + hz,  ox + hx, oy + hy, oz + hz,  ox - hx, oy + hy, oz + hz,  0, 0, 1);
            // Back face (-Z)
            addQuad(ox + hx, oy - hy, oz - hz,  ox - hx, oy - hy, oz - hz,  ox - hx, oy + hy, oz - hz,  ox + hx, oy + hy, oz - hz,  0, 0, -1);
            // Top face (+Y)
            addQuad(ox - hx, oy + hy, oz + hz,  ox + hx, oy + hy, oz + hz,  ox + hx, oy + hy, oz - hz,  ox - hx, oy + hy, oz - hz,  0, 1, 0);
            // Bottom face (-Y)
            addQuad(ox - hx, oy - hy, oz - hz,  ox + hx, oy - hy, oz - hz,  ox + hx, oy - hy, oz + hz,  ox - hx, oy - hy, oz + hz,  0, -1, 0);
            // Right face (+X)
            addQuad(ox + hx, oy - hy, oz + hz,  ox + hx, oy - hy, oz - hz,  ox + hx, oy + hy, oz - hz,  ox + hx, oy + hy, oz + hz,  1, 0, 0);
            // Left face (-X)
            addQuad(ox - hx, oy - hy, oz - hz,  ox - hx, oy - hy, oz + hz,  ox - hx, oy + hy, oz + hz,  ox - hx, oy + hy, oz - hz, -1, 0, 0);
        }

        private void addQuad(float x0, float y0, float z0,
                             float x1, float y1, float z1,
                             float x2, float y2, float z2,
                             float x3, float y3, float z3,
                             float nx, float ny, float nz) {
            int base = vertices.size() / 6;

            addVertex(x0, y0, z0, nx, ny, nz);
            addVertex(x1, y1, z1, nx, ny, nz);
            addVertex(x2, y2, z2, nx, ny, nz);
            addVertex(x3, y3, z3, nx, ny, nz);

            indices.add(base);
            indices.add(base + 1);
            indices.add(base + 2);

            indices.add(base);
            indices.add(base + 2);
            indices.add(base + 3);
        }

        void addCylinder(double x1, double y1, double z1, double x2, double y2, double z2, double radius, int sides) {
            Vector3f p1 = new Vector3f((float) x1, (float) y1, (float) z1);
            Vector3f p2 = new Vector3f((float) x2, (float) y2, (float) z2);
            Vector3f axis = new Vector3f(p2).sub(p1);
            float len = axis.length();
            if (len < 1e-5f) return;
            axis.normalize();

            // Find perpendicular vector
            Vector3f perp = Math.abs(axis.y) < 0.9f ? new Vector3f(0, 1, 0).cross(axis).normalize()
                    : new Vector3f(1, 0, 0).cross(axis).normalize();
            Vector3f binorm = new Vector3f(axis).cross(perp).normalize();

            int baseIdx = vertices.size() / 6;
            float step = (float) (2.0 * Math.PI / sides);

            for (int i = 0; i < sides; i++) {
                float angle = i * step;
                float cos = (float) Math.cos(angle);
                float sin = (float) Math.sin(angle);

                Vector3f radialNorm = new Vector3f(perp).mul(cos).add(new Vector3f(binorm).mul(sin)).normalize();
                Vector3f offset = new Vector3f(radialNorm).mul((float) radius);

                Vector3f v1 = new Vector3f(p1).add(offset);
                Vector3f v2 = new Vector3f(p2).add(offset);

                addVertex(v1.x, v1.y, v1.z, radialNorm.x, radialNorm.y, radialNorm.z);
                addVertex(v2.x, v2.y, v2.z, radialNorm.x, radialNorm.y, radialNorm.z);
            }

            for (int i = 0; i < sides; i++) {
                int next = (i + 1) % sides;
                int current0 = baseIdx + (i * 2);
                int current1 = baseIdx + (i * 2) + 1;
                int next0 = baseIdx + (next * 2);
                int next1 = baseIdx + (next * 2) + 1;

                indices.add(current0);
                indices.add(next0);
                indices.add(current1);

                indices.add(next0);
                indices.add(next1);
                indices.add(current1);
            }
        }

        private void addVertex(float x, float y, float z, float nx, float ny, float nz) {
            vertices.add(x);
            vertices.add(y);
            vertices.add(z);
            vertices.add(nx);
            vertices.add(ny);
            vertices.add(nz);
        }

        ObjLoader.MeshData toMeshData() {
            float[] vArr = new float[vertices.size()];
            for (int i = 0; i < vertices.size(); i++) {
                vArr[i] = vertices.get(i);
            }
            int[] iArr = new int[indices.size()];
            for (int i = 0; i < indices.size(); i++) {
                iArr[i] = indices.get(i);
            }
            return new ObjLoader.MeshData(vArr, iArr);
        }
    }
}
