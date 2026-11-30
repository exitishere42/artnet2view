package de.exit.artnet2view.ui.opengl;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 3D Orbit Camera for OpenGL stage visualization.
 * Supports spherical rotation (orbit) around a focal target, panning, and zooming.
 */
public class Camera {

    private final Vector3f target = new Vector3f(0.0f, 1.8f, 2.0f);
    private float distance = 16.0f;
    private float yaw = 0.0f;     // Rotation in degrees around Y axis
    private float pitch = 22.0f;  // Elevation in degrees above ground
    private float fov = 45.0f;    // Field of view in degrees

    private final Matrix4f viewMatrix = new Matrix4f();
    private final Matrix4f projectionMatrix = new Matrix4f();
    private final Vector3f position = new Vector3f();
    private final Vector3f up = new Vector3f(0.0f, 1.0f, 0.0f);

    /**
     * Constructs camera with default stage viewing angle.
     */
    public Camera() {
        updateMatrices(16.0f / 9.0f);
    }

    /**
     * Updates view and projection matrices based on camera angles and viewport aspect ratio.
     *
     * @param aspectRatio viewport width / height
     */
    public void updateMatrices(float aspectRatio) {
        // Calculate camera position in spherical coordinates
        double radYaw = Math.toRadians(yaw);
        double radPitch = Math.toRadians(pitch);

        float cosPitch = (float) Math.cos(radPitch);
        float sinPitch = (float) Math.sin(radPitch);
        float cosYaw = (float) Math.cos(radYaw);
        float sinYaw = (float) Math.sin(radYaw);

        position.x = target.x + distance * cosPitch * sinYaw;
        position.y = target.y + distance * sinPitch;
        position.z = target.z + distance * cosPitch * cosYaw;

        viewMatrix.identity().lookAt(position, target, up);
        projectionMatrix.identity().perspective((float) Math.toRadians(fov), aspectRatio, 0.1f, 300.0f);
    }

    /**
     * Rotates orbit camera around target point.
     * Natural turntable orbit:
     * - Dragging mouse right rotates the scene to the right.
     * - Dragging mouse up tilts the view upwards towards the trusses.
     *
     * @param deltaX horizontal mouse drag delta
     * @param deltaY vertical mouse drag delta (positive when moving downwards)
     */
    public void onMouseDrag(float deltaX, float deltaY) {
        yaw -= deltaX * 0.35f;
        pitch += deltaY * 0.35f;

        // Clamp pitch to avoid gimbal lock flip (-89 to +89 degrees)
        if (pitch > 89.0f) pitch = 89.0f;
        if (pitch < -89.0f) pitch = -89.0f;
    }

    /**
     * Pans target center point.
     *
     * @param deltaX horizontal mouse delta
     * @param deltaY vertical mouse delta (positive when moving downwards)
     */
    public void onPan(float deltaX, float deltaY) {
        double radYaw = Math.toRadians(yaw);
        float cosYaw = (float) Math.cos(radYaw);
        float sinYaw = (float) Math.sin(radYaw);

        // Right vector
        float rightX = cosYaw;
        float rightZ = -sinYaw;

        float panSpeed = distance * 0.0015f;
        target.x -= rightX * deltaX * panSpeed;
        target.z -= rightZ * deltaX * panSpeed;
        target.y -= deltaY * panSpeed;
    }

    /**
     * Zooms camera towards or away from target.
     *
     * @param scrollDelta mouse wheel delta
     */
    public void onScroll(float scrollDelta) {
        distance -= scrollDelta * 1.2f;
        if (distance < 2.0f) distance = 2.0f;
        if (distance > 60.0f) distance = 60.0f;
    }

    public Matrix4f getViewMatrix() {
        return viewMatrix;
    }

    public Matrix4f getProjectionMatrix() {
        return projectionMatrix;
    }

    public Vector3f getPosition() {
        return position;
    }

    public Vector3f getTarget() {
        return target;
    }

    public float getDistance() {
        return distance;
    }

    public float getYaw() {
        return yaw;
    }

    public float getPitch() {
        return pitch;
    }
}
