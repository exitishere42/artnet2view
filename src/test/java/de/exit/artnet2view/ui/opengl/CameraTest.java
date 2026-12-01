package de.exit.artnet2view.ui.opengl;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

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
    @DisplayName("Panning mouse up (grab-and-drag) should move scene up by shifting target down (-Y)")
    void panMouseUpMovesSceneUp() {
        Camera camera = new Camera();
        float initialTargetY = camera.getTarget().y;

        // Moving mouse up has negative deltaY in window coordinates (deltaY = -20)
        camera.onPan(0.0f, -20.0f);

        assertThat(camera.getTarget().y).isLessThan(initialTargetY);
    }

    @Test
    @DisplayName("Panning mouse down (grab-and-drag) should move scene down by shifting target up (+Y)")
    void panMouseDownMovesSceneDown() {
        Camera camera = new Camera();
        float initialTargetY = camera.getTarget().y;

        // Moving mouse down has positive deltaY in window coordinates (deltaY = +20)
        camera.onPan(0.0f, 20.0f);

        assertThat(camera.getTarget().y).isGreaterThan(initialTargetY);
    }

    private static void settleZoom(Camera camera) {
        for (int i = 0; i < 90; i++) {
            camera.update(0.016f);
            camera.updateMatrices(1280.0f / 720.0f);
        }
    }

    @Test
    @DisplayName("Scrolling mouse wheel up should zoom in smoothly (decrease distance)")
    void scrollUpZoomsIn() {
        Camera camera = new Camera();
        float initialDistance = camera.getDistance();

        camera.onScroll(2.0f);
        // Immediately after scroll, distance has not jumped instantaneously
        assertThat(camera.getDistance()).isEqualTo(initialDistance);

        camera.update(0.016f);
        float afterOneFrame = camera.getDistance();
        assertThat(afterOneFrame).isLessThan(initialDistance);

        settleZoom(camera);
        assertThat(camera.getDistance()).isLessThan(afterOneFrame);
    }

    @Test
    @DisplayName("Scrolling mouse wheel down should zoom out smoothly (increase distance)")
    void scrollDownZoomsOut() {
        Camera camera = new Camera();
        float initialDistance = camera.getDistance();

        camera.onScroll(-2.0f);
        settleZoom(camera);

        assertThat(camera.getDistance()).isGreaterThan(initialDistance);
    }

    @Test
    @DisplayName("Zooming in at right side of viewport shifts target towards cursor (+X)")
    void scrollAtRightSideShiftsTargetRight() {
        Camera camera = new Camera();
        camera.updateMatrices(1280.0f / 720.0f);
        float initialTargetX = camera.getTarget().x;
        float initialDistance = camera.getDistance();

        camera.onScroll(1.0f, 1100.0f, 360.0f, 1280, 720);
        settleZoom(camera);

        assertThat(camera.getDistance()).isLessThan(initialDistance);
        assertThat(camera.getTarget().x).isGreaterThan(initialTargetX);
    }

    @Test
    @DisplayName("Zooming in at left side of viewport shifts target towards cursor (-X)")
    void scrollAtLeftSideShiftsTargetLeft() {
        Camera camera = new Camera();
        camera.updateMatrices(1280.0f / 720.0f);
        float initialTargetX = camera.getTarget().x;

        camera.onScroll(1.0f, 180.0f, 360.0f, 1280, 720);
        settleZoom(camera);

        assertThat(camera.getTarget().x).isLessThan(initialTargetX);
    }

    @Test
    @DisplayName("Zooming in at viewport center keeps horizontal target centered")
    void scrollAtCenterKeepsHorizontalTargetStable() {
        Camera camera = new Camera();
        camera.updateMatrices(1280.0f / 720.0f);

        camera.onScroll(1.0f, 640.0f, 360.0f, 1280, 720);
        settleZoom(camera);

        assertThat(camera.getTarget().x).isCloseTo(0.0f, within(0.01f));
    }

    @Test
    @DisplayName("Scrolling out allows zooming far beyond old 60m limit")
    void scrollOutBeyondOldLimitWorks() {
        Camera camera = new Camera();
        camera.updateMatrices(1280.0f / 720.0f);

        for (int i = 0; i < 85; i++) {
            camera.onScroll(-1.0f, 640.0f, 360.0f, 1280, 720);
        }
        settleZoom(camera);

        assertThat(camera.getDistance()).isGreaterThan(500.0f);
        camera.updateMatrices(1280.0f / 720.0f);
        assertThat(Float.isFinite(camera.getProjectionMatrix().m00())).isTrue();
    }

    @Test
    @DisplayName("Scrolling in past minimum orbit distance moves target forward (dolly-through)")
    void scrollInPastMinDistanceMovesTargetForward() {
        Camera camera = new Camera();
        camera.updateMatrices(1280.0f / 720.0f);

        for (int i = 0; i < 140; i++) {
            camera.onScroll(1.0f, 640.0f, 360.0f, 1280, 720);
            camera.update(0.016f);
            camera.updateMatrices(1280.0f / 720.0f);
        }
        settleZoom(camera);

        assertThat(camera.getDistance()).isCloseTo(0.05f, within(0.001f));
        float targetZBefore = camera.getTarget().z;

        // Scrolling further in should push target forward along look direction (-Z at yaw=0)
        camera.onScroll(3.0f, 640.0f, 360.0f, 1280, 720);
        settleZoom(camera);

        assertThat(camera.getDistance()).isCloseTo(0.05f, within(0.001f));
        assertThat(camera.getTarget().z).isLessThan(targetZBefore);
        assertThat(Float.isFinite(camera.getTarget().x)).isTrue();
        assertThat(Float.isFinite(camera.getTarget().y)).isTrue();
        assertThat(Float.isFinite(camera.getTarget().z)).isTrue();
    }

    @Test
    @DisplayName("Panning still moves target smoothly at minimum orbit distance")
    void panWorksAtMinimalDistance() {
        Camera camera = new Camera();
        for (int i = 0; i < 80; i++) {
            camera.onScroll(1.0f, 640.0f, 360.0f, 1280, 720);
        }
        settleZoom(camera);
        float initialX = camera.getTarget().x;

        camera.onPan(50.0f, 0.0f);

        assertThat(camera.getTarget().x).isNotEqualTo(initialX);
    }
}
