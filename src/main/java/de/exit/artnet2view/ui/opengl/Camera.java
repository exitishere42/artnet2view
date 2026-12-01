package de.exit.artnet2view.ui.opengl;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 3D Orbit Camera for OpenGL stage visualization.
 * Supports spherical rotation (orbit) around a focal target, panning, and zooming.
 */
public class Camera {

    private static final float MIN_DISTANCE = 0.05f;
    private static final float MAX_DISTANCE = 100_000.0f;
    private static final float ZOOM_DAMPING_SPEED = 16.0f;

    private final Vector3f target = new Vector3f(0.0f, 1.8f, 2.0f);
    private final Vector3f desiredTarget = new Vector3f(0.0f, 1.8f, 2.0f);
    private float distance = 16.0f;
    private float desiredDistance = 16.0f;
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
        float near = Math.max(0.01f, Math.min(0.5f, distance * 0.005f));
        float far = Math.max(500.0f, distance * 15.0f);
        projectionMatrix.identity().perspective((float) Math.toRadians(fov), aspectRatio, near, far);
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
     * Pans target center point parallel to the camera view plane (grab-and-drag).
     *
     * @param deltaX horizontal mouse delta (positive when moving right)
     * @param deltaY vertical mouse delta (positive when moving downwards)
     */
    public void onPan(float deltaX, float deltaY) {
        double radYaw = Math.toRadians(yaw);
        double radPitch = Math.toRadians(pitch);
        float cosYaw = (float) Math.cos(radYaw);
        float sinYaw = (float) Math.sin(radYaw);
        float cosPitch = (float) Math.cos(radPitch);
        float sinPitch = (float) Math.sin(radPitch);

        // Camera right vector on horizontal XZ plane
        float rightX = cosYaw;
        float rightZ = -sinYaw;

        // Camera up vector orthogonal to view direction and right vector
        float upX = -sinPitch * sinYaw;
        float upY = cosPitch;
        float upZ = -sinPitch * cosYaw;

        float panSpeed = Math.max(distance, 0.25f) * 0.0015f;
        float panX = -rightX * deltaX * panSpeed + upX * deltaY * panSpeed;
        float panY = upY * deltaY * panSpeed;
        float panZ = -rightZ * deltaX * panSpeed + upZ * deltaY * panSpeed;

        target.add(panX, panY, panZ);
        desiredTarget.add(panX, panY, panZ);
    }

    /**
     * Advances smooth camera zoom interpolation by one frame.
     *
     * @param deltaSeconds elapsed frame time in seconds
     */
    public void update(float deltaSeconds) {
        if (deltaSeconds <= 0.0f) {
            return;
        }
        float alpha = 1.0f - (float) Math.exp(-ZOOM_DAMPING_SPEED * deltaSeconds);
        distance += (desiredDistance - distance) * alpha;
        target.lerp(desiredTarget, alpha);

        if (Math.abs(desiredDistance - distance) < 1e-4f) {
            distance = desiredDistance;
        }
        if (target.distanceSquared(desiredTarget) < 1e-7f) {
            target.set(desiredTarget);
        }
    }

    /**
     * Zooms camera towards or away from target.
     *
     * @param scrollDelta mouse wheel delta
     */
    public void onScroll(float scrollDelta) {
        onScroll(scrollDelta, 0.0f, 0.0f, 0, 0);
    }

    /**
     * Zooms camera towards or away from the 3D point under the mouse cursor.
     * Supports infinite zoom: zooming out has no practical stage limit, and zooming in
     * past {@link #MIN_DISTANCE} smoothly dollies the target forward into the scene.
     *
     * @param scrollDelta    mouse wheel delta (positive = zoom in)
     * @param mouseX         cursor X in window pixels
     * @param mouseY         cursor Y in window pixels
     * @param viewportWidth  viewport width in pixels
     * @param viewportHeight viewport height in pixels
     */
    public void onScroll(float scrollDelta, float mouseX, float mouseY, int viewportWidth, int viewportHeight) {
        if (scrollDelta == 0.0f) {
            return;
        }

        float oldDesiredDistance = this.desiredDistance;
        float zoomFactor = (float) Math.pow(0.92, scrollDelta);
        float rawNewDistance = oldDesiredDistance * zoomFactor;

        if (scrollDelta > 0.0f && rawNewDistance <= MIN_DISTANCE) {
            this.desiredDistance = MIN_DISTANCE;
            Vector3f dollyDir = computeDollyDirection(mouseX, mouseY, viewportWidth, viewportHeight);
            if (dollyDir != null) {
                float step = Math.max(0.08f, Math.abs(scrollDelta) * 0.20f);
                desiredTarget.fma(step, dollyDir);
            }
            return;
        }

        float newDistance = Math.max(MIN_DISTANCE, Math.min(MAX_DISTANCE, rawNewDistance));

        if (viewportWidth > 0 && viewportHeight > 0 && oldDesiredDistance > 0.0001f && newDistance != oldDesiredDistance) {
            Vector3f anchor = computeCursorAnchor(mouseX, mouseY, viewportWidth, viewportHeight);
            if (anchor != null) {
                float ratio = newDistance / oldDesiredDistance;
                desiredTarget.set(
                        anchor.x + (desiredTarget.x - anchor.x) * ratio,
                        anchor.y + (desiredTarget.y - anchor.y) * ratio,
                        anchor.z + (desiredTarget.z - anchor.z) * ratio
                );
            }
        }

        this.desiredDistance = newDistance;
    }

    private Vector3f computeDollyDirection(float mouseX, float mouseY, int viewportWidth, int viewportHeight) {
        if (viewportWidth > 0 && viewportHeight > 0) {
            Vector3f rayDir = computeCursorRayDirection(mouseX, mouseY, viewportWidth, viewportHeight);
            if (rayDir != null) {
                return rayDir;
            }
        }
        Vector3f forward = new Vector3f(target).sub(position);
        return forward.lengthSquared() > 1e-6f ? forward.normalize() : null;
    }

    private Vector3f computeCursorRayDirection(float mouseX, float mouseY, int viewportWidth, int viewportHeight) {
        float ndcX = (2.0f * mouseX) / viewportWidth - 1.0f;
        float ndcY = 1.0f - (2.0f * mouseY) / viewportHeight;

        Matrix4f invProjView = new Matrix4f(projectionMatrix).mul(viewMatrix);
        if (Math.abs(invProjView.determinant()) < 1e-8f) {
            return null;
        }
        invProjView.invert();

        Vector3f nearPoint = invProjView.transformProject(new Vector3f(ndcX, ndcY, -1.0f));
        Vector3f farPoint = invProjView.transformProject(new Vector3f(ndcX, ndcY, 1.0f));
        Vector3f rayDir = farPoint.sub(nearPoint);
        return rayDir.lengthSquared() > 1e-8f ? rayDir.normalize() : null;
    }

    /**
     * Computes a 3D world-space anchor point along the cursor ray.
     * Prefers intersection with the stage floor (Y = 0) when looking downwards,
     * falling back to the plane perpendicular to the camera view through {@link #target}.
     */
    private Vector3f computeCursorAnchor(float mouseX, float mouseY, int viewportWidth, int viewportHeight) {
        Vector3f rayDir = computeCursorRayDirection(mouseX, mouseY, viewportWidth, viewportHeight);
        if (rayDir == null) {
            return null;
        }

        // Primary: intersect stage floor Y = 0
        float maxFloorRange = Math.max(80.0f, distance * 10.0f);
        if (rayDir.y < -0.001f && position.y > 0.0f) {
            float tFloor = -position.y / rayDir.y;
            if (tFloor > 0.0f && tFloor < maxFloorRange) {
                return new Vector3f(position).fma(tFloor, rayDir);
            }
        }

        // Fallback: intersect plane through target perpendicular to camera forward direction
        Vector3f camForward = new Vector3f(target).sub(position);
        if (camForward.lengthSquared() < 1e-6f) {
            return null;
        }
        camForward.normalize();

        float denom = rayDir.dot(camForward);
        if (Math.abs(denom) > 0.001f) {
            float tPlane = new Vector3f(target).sub(position).dot(camForward) / denom;
            if (tPlane > 0.0f) {
                return new Vector3f(position).fma(tPlane, rayDir);
            }
        }

        return null;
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
