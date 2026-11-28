package de.exit.artnet2view.ui.canvas;

import javafx.geometry.Point3D;
import javafx.scene.Node;
import javafx.scene.PerspectiveCamera;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.input.ZoomEvent;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Translate;

/**
 * 3D Orbit Camera Controller mit intuitiver CAD-Navigation nach SolidCraft-Vorbild.
 * <p>
 * Steuerung:
 * <ul>
 *   <li><b>Linksklick + Ziehen (LMB Drag):</b> Orbit / Drehen (Yaw um Y-Achse, Pitch um X-Achse)</li>
 *   <li><b>Rechtsklick + Ziehen (RMB Drag):</b> Orbit / Drehen (Yaw um Y-Achse, Pitch um X-Achse)</li>
 *   <li><b>Mittlere Maustaste + Ziehen (MMB Drag):</b> Pan / Verschieben der Ansicht</li>
 *   <li><b>Mausrad / Touchpad-Pinch:</b> Stufenloser Zoom in / out</li>
 *   <li><b>Laptop/Touchpad Modifikatoren:</b> Shift+LMB = Pan, Alt/Ctrl+LMB = Orbit</li>
 * </ul>
 * </p>
 */
public class OrbitCameraController {

    private final PerspectiveCamera camera;

    // Transform chain: Pivot (Pan) -> Yaw (Y) -> Pitch (X) -> Distance (Zoom)
    private final Translate pivotTranslate = new Translate(0, 0, 0);
    private final Rotate rotateY = new Rotate(0, Rotate.Y_AXIS);
    private final Rotate rotateX = new Rotate(-25, Rotate.X_AXIS);
    private final Translate cameraDistance = new Translate(0, 0, -15);

    private double mouseAnchorX;
    private double mouseAnchorY;

    // Touchpad Pan Mode Toggle
    private boolean forcePanMode = false;

    private static final double DEFAULT_DISTANCE = 15.0;
    private static final double DEFAULT_PITCH = -25.0;
    private static final double DEFAULT_YAW = 0.0;

    public OrbitCameraController(PerspectiveCamera camera) {
        this.camera = camera;
        this.camera.setNearClip(0.1);
        this.camera.setFarClip(1000.0);
        this.camera.setFieldOfView(45.0);

        this.camera.getTransforms().addAll(pivotTranslate, rotateY, rotateX, cameraDistance);
    }

    /**
     * Registriert die Maus-, Touchpad-Scroll- und Zoom-Listener am Ziel-Knoten (SubScene).
     *
     * @param target Ziel-Knoten der SubScene
     */
    public void attachListeners(Node target) {
        target.setOnMousePressed(this::handleMousePressed);
        target.setOnMouseDragged(this::handleMouseDragged);
        target.setOnScroll(this::handleScroll);
        target.setOnZoom(this::handleZoom);
    }

    public void handleMousePressed(MouseEvent e) {
        mouseAnchorX = e.getSceneX();
        mouseAnchorY = e.getSceneY();
    }

    public void handleMouseDragged(MouseEvent e) {
        double deltaX = e.getSceneX() - mouseAnchorX;
        double deltaY = e.getSceneY() - mouseAnchorY;
        mouseAnchorX = e.getSceneX();
        mouseAnchorY = e.getSceneY();

        // LMB Drag (ohne Modifier): Orbit wie RMB Drag
        // LMB + Shift: Pan | LMB + Alt/Ctrl: Orbit (Touchpad-Fallback)
        boolean isOrbit = e.getButton() == MouseButton.SECONDARY
                || (e.getButton() == MouseButton.PRIMARY && !e.isShiftDown() && !e.isAltDown() && !e.isControlDown())
                || (e.isAltDown() && e.getButton() == MouseButton.PRIMARY)
                || (e.isControlDown() && e.getButton() == MouseButton.PRIMARY);

        boolean isPan = forcePanMode
                || e.getButton() == MouseButton.MIDDLE
                || (e.isShiftDown() && e.getButton() == MouseButton.PRIMARY);

        if (isOrbit) {
            // SolidCraft Orbit: RMB Drag dreht frei um Zentrum
            double orbitSpeed = 0.35;
            rotateY.setAngle(rotateY.getAngle() + deltaX * orbitSpeed);
            double newPitch = rotateX.getAngle() - deltaY * orbitSpeed;
            if (newPitch > -89.0 && newPitch < 89.0) {
                rotateX.setAngle(newPitch);
            }
        } else if (isPan) {
            // SolidCraft CAD View-Plane Pan: Verschiebt den Bildausschnitt parallel zur aktuellen Kamera-Ansichtsebene
            double currentDist = Math.abs(cameraDistance.getZ());
            double panSpeed = 0.015 * (currentDist / 15.0);

            // Lokales Delta im Kamerasystem (X = rechts, Y = unten)
            Point3D deltaCam = new Point3D(deltaX * panSpeed, deltaY * panSpeed, 0);

            // Transformation des 2D-Kamerabewegungsvektors in den 3D-Weltraum via aktueller Pitch- und Yaw-Rotation
            Point3D deltaWorld = rotateY.deltaTransform(rotateX.deltaTransform(deltaCam));

            pivotTranslate.setX(pivotTranslate.getX() - deltaWorld.getX());
            pivotTranslate.setY(pivotTranslate.getY() - deltaWorld.getY());
            pivotTranslate.setZ(pivotTranslate.getZ() - deltaWorld.getZ());
        }
        // Linksklick ohne Modifikator tut bewusst nichts (reine Selektion)
    }

    /**
     * Gedämpfter Zoom via Scrollrad oder 2-Finger-Geste.
     */
    public void handleScroll(ScrollEvent e) {
        double delta = e.getDeltaY();
        if (Math.abs(delta) > 0.001) {
            double currentDist = Math.abs(cameraDistance.getZ());
            double zoomFactor = 0.025 * (currentDist / 15.0);
            double newZ = cameraDistance.getZ() + (delta * zoomFactor);
            // Begrenzung zwischen 1m und 150m
            cameraDistance.setZ(Math.max(-150.0, Math.min(-1.0, newZ)));
        }
    }

    /**
     * Natives Touchpad Pinch-to-Zoom.
     */
    public void handleZoom(ZoomEvent e) {
        double factor = e.getZoomFactor();
        if (factor > 0.0) {
            double newZ = cameraDistance.getZ() / factor;
            cameraDistance.setZ(Math.max(-150.0, Math.min(-1.0, newZ)));
        }
        e.consume();
    }

    public void zoomIn() {
        double current = cameraDistance.getZ();
        cameraDistance.setZ(Math.min(-1.0, current * 0.85));
    }

    public void zoomOut() {
        double current = cameraDistance.getZ();
        cameraDistance.setZ(Math.max(-150.0, current * 1.15));
    }

    public boolean isForcePanMode() {
        return forcePanMode;
    }

    public void setForcePanMode(boolean forcePanMode) {
        this.forcePanMode = forcePanMode;
    }

    public void resetView() {
        pivotTranslate.setX(0);
        pivotTranslate.setY(0);
        pivotTranslate.setZ(0);
        rotateY.setAngle(DEFAULT_YAW);
        rotateX.setAngle(DEFAULT_PITCH);
        cameraDistance.setZ(-DEFAULT_DISTANCE);
    }

    public void setTopView() {
        pivotTranslate.setX(0);
        pivotTranslate.setY(0);
        pivotTranslate.setZ(0);
        rotateY.setAngle(0);
        rotateX.setAngle(-89.0);
    }

    public void setFrontView() {
        pivotTranslate.setX(0);
        pivotTranslate.setY(0);
        pivotTranslate.setZ(0);
        rotateY.setAngle(0);
        rotateX.setAngle(0);
    }

    public void setSideView() {
        pivotTranslate.setX(0);
        pivotTranslate.setY(0);
        pivotTranslate.setZ(0);
        rotateY.setAngle(90.0);
        rotateX.setAngle(0);
    }

    public PerspectiveCamera getCamera() {
        return camera;
    }

    public double getYaw() {
        return rotateY.getAngle();
    }

    public double getPitch() {
        return rotateX.getAngle();
    }

    public double getPivotX() {
        return pivotTranslate.getX();
    }

    public double getPivotY() {
        return pivotTranslate.getY();
    }

    public double getPivotZ() {
        return pivotTranslate.getZ();
    }

    public double getDistance() {
        return Math.abs(cameraDistance.getZ());
    }
}
