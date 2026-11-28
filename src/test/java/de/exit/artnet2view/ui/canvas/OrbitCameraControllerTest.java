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
    @DisplayName("Clean LMB Drag without modifiers does NOT move or rotate camera (SolidCraft selection only)")
    void testLmbDragDoesNotMoveCamera() {
        PerspectiveCamera camera = new PerspectiveCamera(true);
        OrbitCameraController controller = new OrbitCameraController(camera);

        controller.handleMousePressed(createMouseEvent(MouseEvent.MOUSE_PRESSED, 100, 100, MouseButton.PRIMARY, false, false, false));
        controller.handleMouseDragged(createMouseEvent(MouseEvent.MOUSE_DRAGGED, 200, 200, MouseButton.PRIMARY, false, false, false));

        assertThat(controller.getYaw()).isEqualTo(0.0);
        assertThat(controller.getPitch()).isEqualTo(-25.0);
        assertThat(controller.getPivotX()).isEqualTo(0.0);
        assertThat(controller.getPivotY()).isEqualTo(0.0);
        assertThat(controller.getDistance()).isEqualTo(15.0);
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
}
