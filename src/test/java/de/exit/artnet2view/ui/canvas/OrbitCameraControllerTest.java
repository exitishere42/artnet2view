package de.exit.artnet2view.ui.canvas;

import javafx.application.Platform;
import javafx.scene.PerspectiveCamera;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link OrbitCameraController} SolidCraft-style camera navigation.
 */
class OrbitCameraControllerTest {

    @BeforeAll
    static void initJavaFx() {
        try {
            Platform.startup(() -> {});
        } catch (IllegalStateException ignored) {
            // JavaFX toolkit already initialized
        }
    }

    private MouseEvent createMouseEvent(javafx.event.EventType<MouseEvent> type, double sceneX, double sceneY,
                                        MouseButton button, boolean shiftDown, boolean controlDown, boolean altDown) {
        return new MouseEvent(
                type, sceneX, sceneY, sceneX, sceneY, button, 1,
                shiftDown, controlDown, altDown, false,
                button == MouseButton.PRIMARY, false, button == MouseButton.SECONDARY, button == MouseButton.MIDDLE,
                false, false, null
        );
    }

    @Test
    @DisplayName("Initial camera view has default values")
    void testInitialCameraState() {
        PerspectiveCamera camera = new PerspectiveCamera(true);
        OrbitCameraController controller = new OrbitCameraController(camera);

        assertThat(controller.getYaw()).isEqualTo(0.0);
        assertThat(controller.getPitch()).isEqualTo(-25.0);
        assertThat(controller.getDistance()).isEqualTo(15.0);
        assertThat(controller.getPivotX()).isEqualTo(0.0);
        assertThat(controller.getPivotY()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("RMB Drag rotates camera (Orbit)")
    void testRmbDragOrbits() {
        PerspectiveCamera camera = new PerspectiveCamera(true);
        OrbitCameraController controller = new OrbitCameraController(camera);

        controller.handleMousePressed(createMouseEvent(MouseEvent.MOUSE_PRESSED, 100, 100, MouseButton.SECONDARY, false, false, false));
        controller.handleMouseDragged(createMouseEvent(MouseEvent.MOUSE_DRAGGED, 120, 90, MouseButton.SECONDARY, false, false, false));

        // deltaX = +20, deltaY = -10 -> yaw should increase, pitch should increase
        assertThat(controller.getYaw()).isGreaterThan(0.0);
        assertThat(controller.getPitch()).isGreaterThan(-25.0);
    }

    @Test
    @DisplayName("MMB Drag pans camera")
    void testMmbDragPans() {
        PerspectiveCamera camera = new PerspectiveCamera(true);
        OrbitCameraController controller = new OrbitCameraController(camera);

        controller.handleMousePressed(createMouseEvent(MouseEvent.MOUSE_PRESSED, 100, 100, MouseButton.MIDDLE, false, false, false));
        controller.handleMouseDragged(createMouseEvent(MouseEvent.MOUSE_DRAGGED, 150, 150, MouseButton.MIDDLE, false, false, false));

        // deltaX = +50, deltaY = +50 -> pivotX and pivotY should move
        assertThat(controller.getPivotX()).isNotEqualTo(0.0);
        assertThat(controller.getPivotY()).isNotEqualTo(0.0);
        // Yaw & Pitch must remain unchanged
        assertThat(controller.getYaw()).isEqualTo(0.0);
        assertThat(controller.getPitch()).isEqualTo(-25.0);
    }

    @Test
    @DisplayName("MMB Drag in side view pans along world Z-axis instead of world X-axis")
    void testSideViewPanningMmbDragPansAlongZAxis() {
        PerspectiveCamera camera = new PerspectiveCamera(true);
        OrbitCameraController controller = new OrbitCameraController(camera);
        controller.setSideView(); // yaw = 90.0, pitch = 0.0

        // Drag mouse horizontally by +50 pixels
        controller.handleMousePressed(createMouseEvent(MouseEvent.MOUSE_PRESSED, 100, 100, MouseButton.MIDDLE, false, false, false));
        controller.handleMouseDragged(createMouseEvent(MouseEvent.MOUSE_DRAGGED, 150, 100, MouseButton.MIDDLE, false, false, false));

        // In side view (facing along X axis), horizontal screen movement must move along world Z axis!
        // World X must remain at 0.0
        assertThat(controller.getPivotX()).isCloseTo(0.0, org.assertj.core.data.Offset.offset(0.001));
        assertThat(controller.getPivotZ()).isNotEqualTo(0.0);
    }

    @Test
    @DisplayName("MMB Drag in top view pans along world Z-axis for vertical mouse movement")
    void testTopViewPanningMmbDragPansAlongZAxis() {
        PerspectiveCamera camera = new PerspectiveCamera(true);
        OrbitCameraController controller = new OrbitCameraController(camera);
        controller.setTopView(); // yaw = 0.0, pitch = -89.0

        // Drag mouse vertically by +50 pixels
        controller.handleMousePressed(createMouseEvent(MouseEvent.MOUSE_PRESSED, 100, 100, MouseButton.MIDDLE, false, false, false));
        controller.handleMouseDragged(createMouseEvent(MouseEvent.MOUSE_DRAGGED, 100, 150, MouseButton.MIDDLE, false, false, false));

        // In top view (facing down towards Y), vertical screen movement must move along world Z axis
        // World Y must remain at (or near) 0.0
        assertThat(controller.getPivotY()).isCloseTo(0.0, org.assertj.core.data.Offset.offset(0.05));
        assertThat(controller.getPivotZ()).isNotEqualTo(0.0);
    }

    @Test
    @DisplayName("LMB Drag ohne Modifier dreht die Kamera (Orbit wie RMB)")
    void testLmbDragOrbits() {
        PerspectiveCamera camera = new PerspectiveCamera(true);
        OrbitCameraController controller = new OrbitCameraController(camera);

        controller.handleMousePressed(createMouseEvent(MouseEvent.MOUSE_PRESSED, 100, 100, MouseButton.PRIMARY, false, false, false));
        controller.handleMouseDragged(createMouseEvent(MouseEvent.MOUSE_DRAGGED, 120, 90, MouseButton.PRIMARY, false, false, false));

        // deltaX = +20, deltaY = -10 → Yaw steigt, Pitch steigt (wie RMB)
        assertThat(controller.getYaw()).isGreaterThan(0.0);
        assertThat(controller.getPitch()).isGreaterThan(-25.0);
        // Pan-Achsen unberührt
        assertThat(controller.getPivotX()).isEqualTo(0.0);
        assertThat(controller.getPivotY()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("Shift + LMB Drag pans camera (Touchpad fallback)")
    void testShiftLmbDragPans() {
        PerspectiveCamera camera = new PerspectiveCamera(true);
        OrbitCameraController controller = new OrbitCameraController(camera);

        controller.handleMousePressed(createMouseEvent(MouseEvent.MOUSE_PRESSED, 100, 100, MouseButton.PRIMARY, true, false, false));
        controller.handleMouseDragged(createMouseEvent(MouseEvent.MOUSE_DRAGGED, 120, 140, MouseButton.PRIMARY, true, false, false));

        assertThat(controller.getPivotX()).isNotEqualTo(0.0);
        assertThat(controller.getPivotY()).isNotEqualTo(0.0);
        assertThat(controller.getYaw()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("Alt + LMB Drag orbits camera (Touchpad fallback)")
    void testAltLmbDragOrbits() {
        PerspectiveCamera camera = new PerspectiveCamera(true);
        OrbitCameraController controller = new OrbitCameraController(camera);

        controller.handleMousePressed(createMouseEvent(MouseEvent.MOUSE_PRESSED, 100, 100, MouseButton.PRIMARY, false, false, true));
        controller.handleMouseDragged(createMouseEvent(MouseEvent.MOUSE_DRAGGED, 130, 90, MouseButton.PRIMARY, false, false, true));

        assertThat(controller.getYaw()).isGreaterThan(0.0);
    }

    @Test
    @DisplayName("ZoomIn and ZoomOut modify camera distance within bounds")
    void testZoomControls() {
        PerspectiveCamera camera = new PerspectiveCamera(true);
        OrbitCameraController controller = new OrbitCameraController(camera);

        double initialDist = controller.getDistance();
        controller.zoomIn();
        assertThat(controller.getDistance()).isLessThan(initialDist);

        controller.zoomOut();
        controller.zoomOut();
        assertThat(controller.getDistance()).isGreaterThan(initialDist);
    }

    @Test
    @DisplayName("Preset views set correct yaw, pitch, and pivot")
    void testPresetViews() {
        PerspectiveCamera camera = new PerspectiveCamera(true);
        OrbitCameraController controller = new OrbitCameraController(camera);

        controller.setTopView();
        assertThat(controller.getYaw()).isEqualTo(0.0);
        assertThat(controller.getPitch()).isEqualTo(-89.0);

        controller.setFrontView();
        assertThat(controller.getYaw()).isEqualTo(0.0);
        assertThat(controller.getPitch()).isEqualTo(0.0);

        controller.setSideView();
        assertThat(controller.getYaw()).isEqualTo(90.0);
        assertThat(controller.getPitch()).isEqualTo(0.0);

        controller.resetView();
        assertThat(controller.getYaw()).isEqualTo(0.0);
        assertThat(controller.getPitch()).isEqualTo(-25.0);
    }

    @Test
    @DisplayName("Zooming to mouse pointer shifts pivot towards cursor position when zooming in")
    void testZoomToMousePointerWhenZoomingIn() {
        PerspectiveCamera camera = new PerspectiveCamera(true);
        OrbitCameraController controller = new OrbitCameraController(camera);
        controller.setFrontView(); // yaw = 0, pitch = 0, pivot = (0,0,0)

        double initialDist = controller.getDistance(); // 15.0
        double viewW = 800.0;
        double viewH = 600.0;
        double mouseX = 600.0; // Right of center (center is 400)
        double mouseY = 150.0; // Above center (center is 300)

        controller.zoomTo(initialDist * 0.5, mouseX, mouseY, viewW, viewH);

        assertThat(controller.getDistance()).isEqualTo(initialDist * 0.5);
        // Mouse is to the right -> pivotX should move to the right (> 0)
        assertThat(controller.getPivotX()).isGreaterThan(0.0);
        // Mouse is upwards -> in JavaFX, upwards is negative Y -> pivotY should be < 0
        assertThat(controller.getPivotY()).isLessThan(0.0);
    }

    @Test
    @DisplayName("Zooming at exact screen center leaves pivot untouched")
    void testZoomToCenterKeepsPivotUnchanged() {
        PerspectiveCamera camera = new PerspectiveCamera(true);
        OrbitCameraController controller = new OrbitCameraController(camera);
        controller.setFrontView();

        double initialDist = controller.getDistance();
        double viewW = 800.0;
        double viewH = 600.0;
        double mouseX = 400.0; // Exact center
        double mouseY = 300.0; // Exact center

        controller.zoomTo(initialDist * 0.5, mouseX, mouseY, viewW, viewH);

        assertThat(controller.getDistance()).isEqualTo(initialDist * 0.5);
        assertThat(controller.getPivotX()).isEqualTo(0.0);
        assertThat(controller.getPivotY()).isEqualTo(0.0);
        assertThat(controller.getPivotZ()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("Zooming out shifts pivot away from cursor to preserve cursor-relative anchor")
    void testZoomToMousePointerWhenZoomingOut() {
        PerspectiveCamera camera = new PerspectiveCamera(true);
        OrbitCameraController controller = new OrbitCameraController(camera);
        controller.setFrontView();

        double initialDist = controller.getDistance();
        double viewW = 800.0;
        double viewH = 600.0;
        double mouseX = 600.0; // Right
        double mouseY = 150.0; // Up

        controller.zoomTo(initialDist * 1.5, mouseX, mouseY, viewW, viewH);

        assertThat(controller.getDistance()).isEqualTo(initialDist * 1.5);
        // When zooming out, pivot moves away from cursor
        assertThat(controller.getPivotX()).isLessThan(0.0);
        assertThat(controller.getPivotY()).isGreaterThan(0.0);
    }

    @Test
    @DisplayName("Setting orbit pivot preserves exact camera world position without any visual jump")
    void shouldSetOrbitPivotWithoutChangingCameraWorldPosition() {
        PerspectiveCamera camera = new PerspectiveCamera(true);
        OrbitCameraController controller = new OrbitCameraController(camera);
        controller.resetView(); // yaw = 0, pitch = -25, pivot = (0,0,0), dist = 15

        javafx.geometry.Point3D originalCamPos = controller.getCameraPosition();

        // Click a point on a fixture at (3.0, 1.5, -2.0)
        javafx.geometry.Point3D clickedPoint = new javafx.geometry.Point3D(3.0, 1.5, -2.0);
        controller.setOrbitPivot(clickedPoint);

        // Pivot must now be the clicked point
        assertThat(controller.getPivotX()).isCloseTo(3.0, org.assertj.core.data.Offset.offset(0.001));
        assertThat(controller.getPivotY()).isCloseTo(1.5, org.assertj.core.data.Offset.offset(0.001));
        assertThat(controller.getPivotZ()).isCloseTo(-2.0, org.assertj.core.data.Offset.offset(0.001));

        // Camera world position must remain exactly identical
        javafx.geometry.Point3D newCamPos = controller.getCameraPosition();
        assertThat(newCamPos.getX()).isCloseTo(originalCamPos.getX(), org.assertj.core.data.Offset.offset(0.001));
        assertThat(newCamPos.getY()).isCloseTo(originalCamPos.getY(), org.assertj.core.data.Offset.offset(0.001));
        assertThat(newCamPos.getZ()).isCloseTo(originalCamPos.getZ(), org.assertj.core.data.Offset.offset(0.001));
    }

    @Test
    @DisplayName("Resetting view restores all pivot and camera distance offsets")
    void testResetViewClearsAllOffsets() {
        PerspectiveCamera camera = new PerspectiveCamera(true);
        OrbitCameraController controller = new OrbitCameraController(camera);
        controller.setOrbitPivot(new javafx.geometry.Point3D(5.0, 2.0, -10.0));

        controller.resetView();

        assertThat(controller.getPivotX()).isEqualTo(0.0);
        assertThat(controller.getPivotY()).isEqualTo(0.0);
        assertThat(controller.getPivotZ()).isEqualTo(0.0);
        assertThat(controller.getDistance()).isEqualTo(15.0);
        assertThat(controller.getYaw()).isEqualTo(0.0);
        assertThat(controller.getPitch()).isEqualTo(-25.0);
    }
}
