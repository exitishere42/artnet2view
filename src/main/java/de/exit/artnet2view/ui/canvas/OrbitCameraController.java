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

        // Prüfen, ob eine Orbit-Aktion initiiert wird (LMB oder RMB ohne Pan-Modus / Shift)
        boolean isOrbitCandidate = !forcePanMode
                && (e.getButton() == MouseButton.SECONDARY
                || (e.getButton() == MouseButton.PRIMARY && !e.isShiftDown() && !e.isControlDown() && !e.isShortcutDown()));

        if (isOrbitCandidate) {
            updateOrbitPivotFromClick(e);
        }
    }

    /**
     * Ermittelt den 3D-Klickpunkt und setzt diesen als neuen Pivot-Punkt für die Orbit-Kamera,
     * ohne dass es zu einem optischen Sprung der Kamera kommt (Zero-Jump Repivoting).
     *
     * @param e das auslösende MouseEvent
     */
    public void updateOrbitPivotFromClick(MouseEvent e) {
        javafx.scene.input.PickResult pick = e.getPickResult();
        if (pick != null && pick.getIntersectedNode() != null && !(pick.getIntersectedNode() instanceof javafx.scene.SubScene)) {
            Point3D localHit = pick.getIntersectedPoint();
            if (localHit != null) {
                // Punkt in SubScene- bzw. Weltkoordinaten transformieren
                Point3D worldHit = pick.getIntersectedNode().localToScene(localHit, false);
                if (worldHit != null) {
                    setOrbitPivot(worldHit);
                    return;
                }
            }
        }

        // Fallback für Klick in den leeren Raum:
        // Schnittpunkt des Strahls durch den Klickpunkt mit der aktuellen Kamera-Fokusebene berechnen
        double viewW = 0.0;
        double viewH = 0.0;
        if (e.getSource() instanceof Node n) {
            viewW = n.getLayoutBounds().getWidth();
            viewH = n.getLayoutBounds().getHeight();
        }

        if (viewW > 0 && viewH > 0) {
            double currentDist = Math.abs(cameraDistance.getZ());
            double cx = viewW / 2.0;
            double cy = viewH / 2.0;
            double deltaScreenX = e.getX() - cx;
            double deltaScreenY = e.getY() - cy;

            double fovRad = Math.toRadians(camera.getFieldOfView());
            double hWorld = 2.0 * currentDist * Math.tan(fovRad / 2.0);
            double scale = hWorld / viewH;

            Point3D ptCam = new Point3D(cameraDistance.getX() + deltaScreenX * scale,
                    cameraDistance.getY() + deltaScreenY * scale,
                    0);
            Point3D ptWorld = rotateY.deltaTransform(rotateX.deltaTransform(ptCam));
            Point3D rayHitPoint = new Point3D(
                    pivotTranslate.getX() + ptWorld.getX(),
                    pivotTranslate.getY() + ptWorld.getY(),
                    pivotTranslate.getZ() + ptWorld.getZ()
            );

            setOrbitPivot(rayHitPoint);
        }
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
     * Führt einen stufenlosen Zoom auf eine neue Distanz aus.
     * Wenn Mauskoordinaten und Viewport-Größe übergeben werden, wird der Pivot-Punkt
     * so verschoben, dass der Punkt unter dem Cursor ortsfest bleibt (CAD Zoom-to-Mouse).
     *
     * @param targetDistance gewünschte neue Distanz (wird zwischen 1.0m und 150.0m begrenzt)
     * @param mouseX         X-Koordinate des Mauszeigers im Viewport
     * @param mouseY         Y-Koordinate des Mauszeigers im Viewport
     * @param viewWidth      Breite des sichtbaren 3D-Viewports
     * @param viewHeight     Höhe des sichtbaren 3D-Viewports
     */
    public void zoomTo(double targetDistance, double mouseX, double mouseY, double viewWidth, double viewHeight) {
        double oldDist = Math.abs(cameraDistance.getZ());
        double newDist = Math.max(1.0, Math.min(150.0, targetDistance));
        if (Math.abs(newDist - oldDist) < 1e-6) {
            return;
        }

        // CAD Zoom-to-Mouse: Nur kompensieren wenn Viewport gültige Dimensionen hat
        if (viewWidth > 0 && viewHeight > 0) {
            double cx = viewWidth / 2.0;
            double cy = viewHeight / 2.0;
            double deltaScreenX = mouseX - cx;
            double deltaScreenY = mouseY - cy;

            if (Math.abs(deltaScreenX) > 1e-3 || Math.abs(deltaScreenY) > 1e-3) {
                // Skalierungsfaktor für Pixel auf der Fokusebene bei alter Distanz
                double fovRadians = Math.toRadians(camera.getFieldOfView());
                double hWorld = 2.0 * oldDist * Math.tan(fovRadians / 2.0);
                double scale = hWorld / viewHeight;

                double xCam = deltaScreenX * scale;
                double yCam = deltaScreenY * scale;

                double r = newDist / oldDist;
                double factor = 1.0 - r;

                Point3D deltaCam = new Point3D(xCam * factor, yCam * factor, 0);
                Point3D deltaWorld = rotateY.deltaTransform(rotateX.deltaTransform(deltaCam));

                pivotTranslate.setX(pivotTranslate.getX() + deltaWorld.getX());
                pivotTranslate.setY(pivotTranslate.getY() + deltaWorld.getY());
                pivotTranslate.setZ(pivotTranslate.getZ() + deltaWorld.getZ());
            }
        }

        double r = newDist / oldDist;
        cameraDistance.setX(cameraDistance.getX() * r);
        cameraDistance.setY(cameraDistance.getY() * r);
        cameraDistance.setZ(-newDist);
    }

    /**
     * Gedämpfter Zoom via Scrollrad oder 2-Finger-Geste direkt zur Cursor-Position (CAD Zoom).
     */
    public void handleScroll(ScrollEvent e) {
        double delta = e.getDeltaY();
        if (Math.abs(delta) > 0.001) {
            double currentDist = Math.abs(cameraDistance.getZ());
            double zoomFactor = 0.025 * (currentDist / 15.0);
            double targetDist = currentDist - (delta * zoomFactor);

            double viewW = 0.0;
            double viewH = 0.0;
            if (e.getSource() instanceof Node n) {
                viewW = n.getLayoutBounds().getWidth();
                viewH = n.getLayoutBounds().getHeight();
            }

            zoomTo(targetDist, e.getX(), e.getY(), viewW, viewH);
        }
    }

    /**
     * Natives Touchpad Pinch-to-Zoom zur Cursor-Position.
     */
    public void handleZoom(ZoomEvent e) {
        double factor = e.getZoomFactor();
        if (factor > 0.0) {
            double currentDist = Math.abs(cameraDistance.getZ());
            double targetDist = currentDist / factor;

            double viewW = 0.0;
            double viewH = 0.0;
            if (e.getSource() instanceof Node n) {
                viewW = n.getLayoutBounds().getWidth();
                viewH = n.getLayoutBounds().getHeight();
            }

            zoomTo(targetDist, e.getX(), e.getY(), viewW, viewH);
        }
        e.consume();
    }

    public void zoomIn() {
        double currentDist = Math.abs(cameraDistance.getZ());
        zoomTo(currentDist * 0.85, 0, 0, 0, 0);
    }

    public void zoomOut() {
        double currentDist = Math.abs(cameraDistance.getZ());
        zoomTo(currentDist * 1.15, 0, 0, 0, 0);
    }

    public boolean isForcePanMode() {
        return forcePanMode;
    }

    public void setForcePanMode(boolean forcePanMode) {
        this.forcePanMode = forcePanMode;
    }

    /**
     * Berechnet die aktuelle 3D-Weltposition der Kamera anhand der Transformationskette
     * (Pivot-Translation -> Yaw-Rotation -> Pitch-Rotation -> Distanz-Translation).
     *
     * @return die absolute Weltkoordinate der Kamera als {@link Point3D}
     */
    public Point3D getCameraPosition() {
        Point3D offsetInWorld = rotateY.deltaTransform(rotateX.deltaTransform(
                new Point3D(cameraDistance.getX(), cameraDistance.getY(), cameraDistance.getZ())
        ));
        return new Point3D(
                pivotTranslate.getX() + offsetInWorld.getX(),
                pivotTranslate.getY() + offsetInWorld.getY(),
                pivotTranslate.getZ() + offsetInWorld.getZ()
        );
    }

    /**
     * Setzt den Drehpunkt (Orbit-Pivot) auf eine neue Koordinate, ohne dass die Kamera
     * optisch im Viewport springt (Zero-Jump Repivoting).
     * Der interne Distanzvektor der Kamera wird exakt so angepasst, dass die absolute
     * Weltposition der Kamera identisch bleibt.
     *
     * @param newPivot der neue Drehpunkt im 3D-Raum
     */
    public void setOrbitPivot(Point3D newPivot) {
        if (newPivot == null) {
            return;
        }
        Point3D currentCamPos = getCameraPosition();
        Point3D vWorld = currentCamPos.subtract(newPivot);

        Rotate invY = new Rotate(-rotateY.getAngle(), Rotate.Y_AXIS);
        Rotate invX = new Rotate(-rotateX.getAngle(), Rotate.X_AXIS);
        Point3D vCam = invX.deltaTransform(invY.deltaTransform(vWorld));

        pivotTranslate.setX(newPivot.getX());
        pivotTranslate.setY(newPivot.getY());
        pivotTranslate.setZ(newPivot.getZ());

        cameraDistance.setX(vCam.getX());
        cameraDistance.setY(vCam.getY());
        cameraDistance.setZ(vCam.getZ());
    }

    public void resetView() {
        pivotTranslate.setX(0);
        pivotTranslate.setY(0);
        pivotTranslate.setZ(0);
        rotateY.setAngle(DEFAULT_YAW);
        rotateX.setAngle(DEFAULT_PITCH);
        cameraDistance.setX(0);
        cameraDistance.setY(0);
        cameraDistance.setZ(-DEFAULT_DISTANCE);
    }

    public void setTopView() {
        pivotTranslate.setX(0);
        pivotTranslate.setY(0);
        pivotTranslate.setZ(0);
        rotateY.setAngle(0);
        rotateX.setAngle(-89.0);
        cameraDistance.setX(0);
        cameraDistance.setY(0);
    }

    public void setFrontView() {
        pivotTranslate.setX(0);
        pivotTranslate.setY(0);
        pivotTranslate.setZ(0);
        rotateY.setAngle(0);
        rotateX.setAngle(0);
        cameraDistance.setX(0);
        cameraDistance.setY(0);
    }

    public void setSideView() {
        pivotTranslate.setX(0);
        pivotTranslate.setY(0);
        pivotTranslate.setZ(0);
        rotateY.setAngle(90.0);
        rotateX.setAngle(0);
        cameraDistance.setX(0);
        cameraDistance.setY(0);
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
