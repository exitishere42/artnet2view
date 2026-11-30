package de.exit.artnet2view.ui.opengl;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link Camera} 3D orbit and pan controls.
 */
class CameraTest {

    @Test
    @DisplayName("Dragging mouse right should rotate scene to the right (yaw decreases)")
    void mouseDragRightRotatesSceneRight() {
        Camera camera = new Camera();
        float initialYaw = camera.getYaw();

        // Drag mouse right (deltaX = +20)
        camera.onMouseDrag(20.0f, 0.0f);

        assertThat(camera.getYaw()).isLessThan(initialYaw);
    }

    @Test
    @DisplayName("Dragging mouse up should tilt view upwards to look at trusses (pitch decreases)")
    void mouseDragUpTiltsUpwards() {
        Camera camera = new Camera();
        float initialPitch = camera.getPitch();

        // Moving mouse up has negative deltaY in window coordinates (deltaY = -15)
        camera.onMouseDrag(0.0f, -15.0f);

        assertThat(camera.getPitch()).isLessThan(initialPitch);
    }

    @Test
    @DisplayName("Dragging mouse down should tilt view downwards to look at floor (pitch increases)")
    void mouseDragDownTiltsDownwards() {
        Camera camera = new Camera();
        float initialPitch = camera.getPitch();

        // Moving mouse down has positive deltaY in window coordinates (deltaY = +15)
        camera.onMouseDrag(0.0f, 15.0f);

        assertThat(camera.getPitch()).isGreaterThan(initialPitch);
    }

    @Test
    @DisplayName("Panning mouse up should pan camera target upwards (+Y)")
    void panMouseUpMovesTargetUp() {
        Camera camera = new Camera();
        float initialTargetY = camera.getTarget().y;

        // Moving mouse up has negative deltaY in window coordinates (deltaY = -20)
        camera.onPan(0.0f, -20.0f);

        assertThat(camera.getTarget().y).isGreaterThan(initialTargetY);
    }

    @Test
    @DisplayName("Panning mouse down should pan camera target downwards (-Y)")
    void panMouseDownMovesTargetDown() {
        Camera camera = new Camera();
        float initialTargetY = camera.getTarget().y;

        // Moving mouse down has positive deltaY in window coordinates (deltaY = +20)
        camera.onPan(0.0f, 20.0f);

        assertThat(camera.getTarget().y).isLessThan(initialTargetY);
    }

    @Test
    @DisplayName("Scrolling mouse wheel up should zoom in (decrease distance)")
    void scrollUpZoomsIn() {
        Camera camera = new Camera();
        float initialDistance = camera.getDistance();

        camera.onScroll(2.0f);

        assertThat(camera.getDistance()).isLessThan(initialDistance);
    }

    @Test
    @DisplayName("Scrolling mouse wheel down should zoom out (increase distance)")
    void scrollDownZoomsOut() {
        Camera camera = new Camera();
        float initialDistance = camera.getDistance();

        camera.onScroll(-2.0f);

        assertThat(camera.getDistance()).isGreaterThan(initialDistance);
    }
}
