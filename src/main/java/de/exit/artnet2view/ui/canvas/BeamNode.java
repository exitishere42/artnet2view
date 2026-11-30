package de.exit.artnet2view.ui.canvas;

import javafx.geometry.Point3D;
import javafx.scene.Group;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.CullFace;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.transform.Transform;

/**
 * 3D Volumetric light cone rendering stage haze and beam projection with dynamic
 * floor-plane intersection clipping and bright floor spot projection.
 * <p>
 * Ensures volumetric light beams stop cleanly at the stage floor plane (Y = 0.0)
 * without penetrating through the floor, while casting a realistic floor spot
 * reflecting the fixture's dimmer, color (RGBWA), and strobe state.
 */
public class BeamNode extends Group {

    public static final int SEGMENTS = 14;
    private static final double DEFAULT_MAX_THROW = 15.0;
    private static final double FLOOR_OFFSET = 0.002; // 2mm offset above floor to prevent Z-fighting

    private final TriangleMesh coneMesh;
    private final MeshView coneMeshView;
    private final PhongMaterial coneMaterial;

    private final TriangleMesh floorSpotMesh;
    private final MeshView floorSpotMeshView;
    private final PhongMaterial floorSpotMaterial;

    private double apexRadius = 0.06;
    private double beamAngle = 30.0;
    private double floorY = 0.0;
    private boolean floorHit = false;

    private boolean strobePhase = true;
    private long lastStrobeToggleTime = 0;

    private boolean lastVisibleState = false;
    private double lastDimmer = -1.0;
    private double lastRed = -1.0;
    private double lastGreen = -1.0;
    private double lastBlue = -1.0;
    private double lastWhite = -1.0;

    /**
     * Creates a new BeamNode with specified beam angle and apex lens radius.
     *
     * @param beamAngle  full beam angle in degrees
     * @param apexRadius lens aperture radius in meters (typically 0.06m)
     */
    public BeamNode(double beamAngle, double apexRadius) {
        this.beamAngle = Math.max(1.0, Math.min(120.0, beamAngle));
        this.apexRadius = Math.max(0.01, apexRadius);

        // 1. Cone material (soft translucent atmospheric haze)
        this.coneMaterial = new PhongMaterial();
        this.coneMaterial.setDiffuseColor(Color.color(1.0, 1.0, 1.0, 0.0));
        this.coneMaterial.setSpecularColor(Color.TRANSPARENT);

        // 2. Floor spot material (bright reflective ground illumination)
        this.floorSpotMaterial = new PhongMaterial();
        this.floorSpotMaterial.setDiffuseColor(Color.color(1.0, 1.0, 1.0, 0.0));
        this.floorSpotMaterial.setSpecularColor(Color.web("#222222"));

        // 3. Initialize cone mesh structure
        this.coneMesh = initConeMesh(SEGMENTS);
        this.coneMeshView = new MeshView(coneMesh);
        this.coneMeshView.setMaterial(coneMaterial);
        this.coneMeshView.setCullFace(CullFace.BACK);

        // 4. Initialize floor spot mesh structure
        this.floorSpotMesh = initFloorSpotMesh(SEGMENTS);
        this.floorSpotMeshView = new MeshView(floorSpotMesh);
        this.floorSpotMeshView.setMaterial(floorSpotMaterial);
        this.floorSpotMeshView.setCullFace(CullFace.NONE);

        setVisible(false);
        this.floorSpotMeshView.setVisible(false);
        getChildren().addAll(coneMeshView, floorSpotMeshView);

        // Initial default geometry calculation
        updateFloorGeometry(0.0, this.beamAngle);
    }

    /**
     * Backward-compatible constructor accepting length, apex radius, and base radius.
     */
    public BeamNode(double lengthMeters, double apexRadius, double baseRadius) {
        this(Math.toDegrees(2.0 * Math.atan(Math.max(0.001, baseRadius - apexRadius) / Math.max(0.1, lengthMeters))), apexRadius);
    }

    private static TriangleMesh initConeMesh(int segments) {
        TriangleMesh mesh = new TriangleMesh();
        float[] points = new float[segments * 2 * 3];
        float[] texCoords = new float[]{0, 0, 1, 0, 0, 1, 1, 1};

        int[] faces = new int[segments * 2 * 6];
        int faceIdx = 0;
        for (int i = 0; i < segments; i++) {
            int next = (i + 1) % segments;
            int p0 = i;
            int p1 = next;
            int p2 = segments + i;
            int p3 = segments + next;

            // Outward CCW winding matching CullFace.BACK in Y-down coordinates
            faces[faceIdx++] = p0;
            faces[faceIdx++] = 0;
            faces[faceIdx++] = p2;
            faces[faceIdx++] = 2;
            faces[faceIdx++] = p1;
            faces[faceIdx++] = 1;

            faces[faceIdx++] = p1;
            faces[faceIdx++] = 1;
            faces[faceIdx++] = p2;
            faces[faceIdx++] = 2;
            faces[faceIdx++] = p3;
            faces[faceIdx++] = 3;
        }

        mesh.getPoints().setAll(points);
        mesh.getTexCoords().setAll(texCoords);
        mesh.getFaces().setAll(faces);
        return mesh;
    }

    private static TriangleMesh initFloorSpotMesh(int segments) {
        TriangleMesh mesh = new TriangleMesh();
        float[] points = new float[(1 + segments) * 3];
        float[] texCoords = new float[]{0.5f, 0.5f, 0, 0, 1, 0, 0, 1, 1, 1};

        int[] faces = new int[segments * 6];
        int faceIdx = 0;
        for (int i = 0; i < segments; i++) {
            int p1 = 1 + i;
            int p2 = 1 + ((i + 1) % segments);

            // Triangle fan from center (vertex 0)
            faces[faceIdx++] = 0;
            faces[faceIdx++] = 0;
            faces[faceIdx++] = p1;
            faces[faceIdx++] = 1;
            faces[faceIdx++] = p2;
            faces[faceIdx++] = 2;
        }

        mesh.getPoints().setAll(points);
        mesh.getTexCoords().setAll(texCoords);
        mesh.getFaces().setAll(faces);
        return mesh;
    }

    /**
     * Computes the ray-plane intersection of the beam with the stage floor plane (Y = floorY).
     * Truncates the volumetric cone at the floor surface so it never penetrates into the ground,
     * and positions the floor spot mesh flush with the floor surface.
     *
     * @param targetFloorY    world Y coordinate of the stage floor plane (typically 0.0)
     * @param beamAngleDegrees full beam angle in degrees
     */
    public void updateFloorGeometry(double targetFloorY, double beamAngleDegrees) {
        this.floorY = targetFloorY;
        this.beamAngle = Math.max(1.0, Math.min(120.0, beamAngleDegrees));

        Transform t = getLocalToSceneTransform();
        Point3D pWorld = t.transform(0, 0, 0);
        Point3D dWorld = t.transform(0, 1, 0).subtract(pWorld);
        double len = Math.sqrt(dWorld.getX() * dWorld.getX() + dWorld.getY() * dWorld.getY() + dWorld.getZ() * dWorld.getZ());
        if (len > 1e-6) {
            dWorld = new Point3D(dWorld.getX() / len, dWorld.getY() / len, dWorld.getZ() / len);
        }
        Point3D rWorld = t.transform(1, 0, 0).subtract(pWorld);
        Point3D uWorld = t.transform(0, 0, 1).subtract(pWorld);

        double dy = dWorld.getY();
        double alpha = Math.toRadians(this.beamAngle / 2.0);
        double tanAlpha = Math.tan(alpha);
        double r0 = apexRadius;

        // Check if beam points downwards towards the floor
        double tCenter = (dy > 0.02) ? ((floorY - pWorld.getY()) / dy) : -1.0;
        this.floorHit = (dy > 0.02 && tCenter > 0.1 && tCenter < 35.0 && pWorld.getY() < floorY);

        float[] conePoints = new float[SEGMENTS * 2 * 3];
        float[] spotPoints = new float[(1 + SEGMENTS) * 3];

        if (floorHit) {
            // Center of the floor spot in local coordinates
            // Offset slightly back along beam towards lens to prevent Z-fighting with floor plane
            double offsetDist = FLOOR_OFFSET / dy;
            double localSpotCenterY = Math.max(0.1, tCenter - offsetDist);

            spotPoints[0] = 0.0f;
            spotPoints[1] = (float) localSpotCenterY;
            spotPoints[2] = 0.0f;

            for (int i = 0; i < SEGMENTS; i++) {
                double angle = 2.0 * Math.PI * i / SEGMENTS;
                double cos = Math.cos(angle);
                double sin = Math.sin(angle);

                // Local apex vertex
                conePoints[i * 3] = (float) (cos * r0);
                conePoints[i * 3 + 1] = 0.0f;
                conePoints[i * 3 + 2] = (float) (sin * r0);

                // Ray direction for segment i in world space
                double rayDy = dy + tanAlpha * (cos * rWorld.getY() + sin * uWorld.getY());
                double apexY = pWorld.getY() + r0 * (cos * rWorld.getY() + sin * uWorld.getY());

                double ti = (rayDy > 0.02) ? ((floorY - apexY) / rayDy) : tCenter;
                if (ti < 0.1 || ti > 40.0) {
                    ti = tCenter;
                }

                double r1 = r0 + ti * tanAlpha;
                float bx = (float) (cos * r1);
                float by = (float) ti;
                float bz = (float) (sin * r1);

                // Base vertex of cone (touches floor plane at Y = floorY)
                conePoints[(SEGMENTS + i) * 3] = bx;
                conePoints[(SEGMENTS + i) * 3 + 1] = by;
                conePoints[(SEGMENTS + i) * 3 + 2] = bz;

                // Floor spot perimeter vertex (offset slightly to prevent Z-fighting)
                double localPerimeterY = Math.max(0.1, ti - offsetDist);
                spotPoints[(1 + i) * 3] = bx;
                spotPoints[(1 + i) * 3 + 1] = (float) localPerimeterY;
                spotPoints[(1 + i) * 3 + 2] = bz;
            }

            floorSpotMesh.getPoints().setAll(spotPoints);
            floorSpotMeshView.setVisible(lastVisibleState);
        } else {
            // Beam points away from floor (e.g. up into the air or ceiling)
            double throwDist = DEFAULT_MAX_THROW;
            double r1 = r0 + throwDist * tanAlpha;

            for (int i = 0; i < SEGMENTS; i++) {
                double angle = 2.0 * Math.PI * i / SEGMENTS;
                double cos = Math.cos(angle);
                double sin = Math.sin(angle);

                conePoints[i * 3] = (float) (cos * r0);
                conePoints[i * 3 + 1] = 0.0f;
                conePoints[i * 3 + 2] = (float) (sin * r0);

                conePoints[(SEGMENTS + i) * 3] = (float) (cos * r1);
                conePoints[(SEGMENTS + i) * 3 + 1] = (float) throwDist;
                conePoints[(SEGMENTS + i) * 3 + 2] = (float) (sin * r1);
            }

            floorSpotMeshView.setVisible(false);
        }

        coneMesh.getPoints().setAll(conePoints);
    }

    /**
     * Updates the volumetric beam and floor spot appearance if dimmer, color, or strobe visibility changed.
     *
     * @return {@code true} if a visual property was modified, {@code false} if skipped via dirty check
     */
    public boolean update(double dimmerNorm, double redNorm, double greenNorm, double blueNorm, double whiteNorm,
                          boolean strobeActive, double strobeHz) {
        if (dimmerNorm <= 0.001) {
            if (!lastVisibleState) {
                return false;
            }
            lastVisibleState = false;
            setVisible(false);
            floorSpotMeshView.setVisible(false);
            return true;
        }

        if (strobeActive && strobeHz > 0) {
            long now = System.currentTimeMillis();
            long periodMs = (long) (1000.0 / strobeHz);
            if (now - lastStrobeToggleTime > (periodMs / 2)) {
                strobePhase = !strobePhase;
                lastStrobeToggleTime = now;
            }
            if (!strobePhase) {
                if (!lastVisibleState) {
                    return false;
                }
                lastVisibleState = false;
                setVisible(false);
                floorSpotMeshView.setVisible(false);
                return true;
            }
        }

        boolean changed = !lastVisibleState;
        if (!lastVisibleState) {
            lastVisibleState = true;
            setVisible(true);
            floorSpotMeshView.setVisible(floorHit);
        }

        if (Math.abs(dimmerNorm - lastDimmer) > 1e-4
                || Math.abs(redNorm - lastRed) > 1e-4
                || Math.abs(greenNorm - lastGreen) > 1e-4
                || Math.abs(blueNorm - lastBlue) > 1e-4
                || Math.abs(whiteNorm - lastWhite) > 1e-4) {
            lastDimmer = dimmerNorm;
            lastRed = redNorm;
            lastGreen = greenNorm;
            lastBlue = blueNorm;
            lastWhite = whiteNorm;

            double r = Math.min(1.0, redNorm + (whiteNorm * 0.95));
            double g = Math.min(1.0, greenNorm + (whiteNorm * 0.95));
            double b = Math.min(1.0, blueNorm + (whiteNorm * 0.85));

            if (r < 0.01 && g < 0.01 && b < 0.01) {
                r = 1.0;
                g = 0.95;
                b = 0.90;
            }

            // Atmospheric volumetric beam: soft translucency
            double coneAlpha = Math.min(0.50, dimmerNorm * 0.40);
            coneMaterial.setDiffuseColor(Color.color(r, g, b, coneAlpha));

            // Floor spot: bright luminous reflection on the floor surface
            double spotAlpha = Math.min(0.85, dimmerNorm * 0.75);
            floorSpotMaterial.setDiffuseColor(Color.color(r, g, b, spotAlpha));
            floorSpotMaterial.setSpecularColor(Color.color(r * 0.35, g * 0.35, b * 0.35));

            changed = true;
        }

        return changed;
    }

    public MeshView getConeMeshView() {
        return coneMeshView;
    }

    public MeshView getFloorSpotMeshView() {
        return floorSpotMeshView;
    }

    public boolean isFloorHit() {
        return floorHit;
    }

    public double getFloorY() {
        return floorY;
    }

    public double getBeamAngle() {
        return beamAngle;
    }
}
