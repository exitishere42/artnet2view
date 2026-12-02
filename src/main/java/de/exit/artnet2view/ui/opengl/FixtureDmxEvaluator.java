package de.exit.artnet2view.ui.opengl;

import de.exit.artnet2view.core.artnet.DmxUniverseBuffer;
import de.exit.artnet2view.core.dmx.ChannelMapping;
import de.exit.artnet2view.core.fixture.ChannelType;
import de.exit.artnet2view.core.fixture.DmxMode;
import de.exit.artnet2view.core.model.Fixture;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Evaluates DMX universe buffers and spatial coordinates for a fixture into an OpenGL render state.
 * Handles coordinate system conversion (Y-up in OpenGL), color mixing (RGB + White + Amber),
 * master dimmer fallback for profile modes without dedicated dimmer channels,
 * and exact floor collision calculation.
 */
public final class FixtureDmxEvaluator {

    public static final float STAGE_FLOOR_WIDTH = 28.0f;
    public static final float STAGE_FLOOR_DEPTH = 18.0f;
    public static final float STAGE_HALF_WIDTH = STAGE_FLOOR_WIDTH * 0.5f;
    public static final float STAGE_HALF_DEPTH = STAGE_FLOOR_DEPTH * 0.5f;
    public static final float VOID_STOP_DISTANCE = 14.0f;

    private FixtureDmxEvaluator() {
    }

    /**
     * Computed light state ready for rendering.
     */
    public record LightState(
            Vector3f worldPos,
            Vector3f direction,
            Vector3f color,
            Vector3f floorHitPos,
            float intensity,
            float beamAngle,
            float beamLength,
            float baseRadius,
            float yaw,
            float pitch,
            boolean hitsFloor
    ) {}

    private static boolean isWarmWhiteFixture(Fixture fixture) {
        if (fixture == null || fixture.name() == null) {
            return false;
        }
        String key = fixture.name().toLowerCase(java.util.Locale.ROOT);
        return key.contains("cobpar70")
                || key.contains("cobpar100")
                || key.contains("duoblind")
                || key.contains("warm")
                || key.matches(".*\\bww\\b.*");
    }

    /**
     * Evaluates the current light state of a fixture from DMX buffer and 3D transforms using the system clock.
     *
     * @param fixture the fixture entity
     * @param buffer DMX buffer (can be null for offline evaluation)
     * @return fully computed light state
     */
    public static LightState evaluate(Fixture fixture, DmxUniverseBuffer buffer) {
        return evaluate(fixture, buffer, System.nanoTime() / 1_000_000_000.0);
    }

    /**
     * Evaluates the current light state of a fixture at an explicit timestamp in seconds (deterministic for testing).
     *
     * @param fixture     the fixture entity
     * @param buffer      DMX buffer (can be null for offline evaluation)
     * @param timeSeconds current time in seconds for shutter/strobe modulation
     * @return fully computed light state
     */
    public static LightState evaluate(Fixture fixture, DmxUniverseBuffer buffer, double timeSeconds) {
        int universe = fixture.universe();
        int start = fixture.startChannel(); // 1-based start channel

        int pan = 0;
        int panFine = 0;
        int tilt = 128;
        int tiltFine = 0;
        int dimmer = 255;
        int r = 255;
        int g = 255;
        int b = 255;
        int w = 0;
        int amber = 0;
        int shutter = 0;

        DmxMode mode = fixture.dmxMode();
        if (mode != null) {
            int panOff = mode.findChannelOffset(ChannelType.PAN);
            int panFineOff = mode.findChannelOffset(ChannelType.PAN_FINE);
            int tiltOff = mode.findChannelOffset(ChannelType.TILT);
            int tiltFineOff = mode.findChannelOffset(ChannelType.TILT_FINE);
            int dimmerOff = mode.findChannelOffset(ChannelType.DIMMER);
            int rOff = mode.findChannelOffset(ChannelType.RED);
            int gOff = mode.findChannelOffset(ChannelType.GREEN);
            int bOff = mode.findChannelOffset(ChannelType.BLUE);
            int wOff = mode.findChannelOffset(ChannelType.WHITE);
            int amberOff = mode.findChannelOffset(ChannelType.AMBER);
            int shutterOff = mode.findChannelOffset(ChannelType.SHUTTER);

            if (buffer != null) {
                if (panOff >= 0) pan = buffer.getChannel(universe, start + panOff);
                if (panFineOff >= 0) panFine = buffer.getChannel(universe, start + panFineOff);
                if (tiltOff >= 0) tilt = buffer.getChannel(universe, start + tiltOff);
                if (tiltFineOff >= 0) tiltFine = buffer.getChannel(universe, start + tiltFineOff);

                boolean warmWhite = isWarmWhiteFixture(fixture);
                int defaultR = 255;
                int defaultG = warmWhite ? 199 : 255;
                int defaultB = warmWhite ? 122 : 255;

                r = (rOff >= 0) ? buffer.getChannel(universe, start + rOff) : defaultR;
                g = (gOff >= 0) ? buffer.getChannel(universe, start + gOff) : defaultG;
                b = (bOff >= 0) ? buffer.getChannel(universe, start + bOff) : defaultB;
                w = (wOff >= 0) ? buffer.getChannel(universe, start + wOff) : 0;
                amber = (amberOff >= 0) ? buffer.getChannel(universe, start + amberOff) : 0;
                shutter = (shutterOff >= 0) ? buffer.getChannel(universe, start + shutterOff) : 0;

                if (dimmerOff >= 0) {
                    dimmer = buffer.getChannel(universe, start + dimmerOff);
                } else {
                    // Fallback for profiles without dedicated master dimmer (e.g. Cameo 5CH RGBWA, 3CH RGB)
                    dimmer = Math.max(Math.max(r, g), Math.max(Math.max(b, w), amber));
                }
            }
        } else if (fixture.type().isMovingHead()) {
            if (buffer != null) {
                pan = buffer.getChannel(universe, start);
                panFine = buffer.getChannel(universe, start + 1);
                tilt = buffer.getChannel(universe, start + 2);
                tiltFine = buffer.getChannel(universe, start + 3);
                dimmer = buffer.getChannel(universe, start + 5);
                r = buffer.getChannel(universe, start + 7);
                g = buffer.getChannel(universe, start + 8);
                b = buffer.getChannel(universe, start + 9);
                w = buffer.getChannel(universe, start + 10);
            }
        } else {
            // Generic LED PAR / Dimmer
            if (buffer != null) {
                r = buffer.getChannel(universe, start);
                g = buffer.getChannel(universe, start + 1);
                b = buffer.getChannel(universe, start + 2);
                dimmer = Math.max(r, Math.max(g, b));
            }
        }

        // Color calculation with Amber & White enhancement
        float normR = r / 255.0f;
        float normG = g / 255.0f;
        float normB = b / 255.0f;
        float normW = w / 255.0f;
        float normA = amber / 255.0f;

        float finalR = Math.min(1.0f, normR + normW * 0.7f + normA * 1.0f);
        float finalG = Math.min(1.0f, normG + normW * 0.7f + normA * 0.65f);
        float finalB = Math.min(1.0f, normB + normW * 0.7f + normA * 0.05f);
        Vector3f color = new Vector3f(finalR, finalG, finalB);

        float intensity = dimmer / 255.0f;
        boolean isStrobeFixture = fixture.name() != null
                && fixture.name().toLowerCase(java.util.Locale.ROOT).contains("strobe");

        if (isStrobeFixture) {
            if (shutter <= 10) {
                intensity = 0.0f;
            } else {
                // Eurolite DMX-Gigastrobe: 1 to 12 flashes per second (1-12 Hz), crisp 14% duty-cycle flash
                double freqHz = 1.0 + ((shutter - 10) / 245.0) * 11.0;
                double phase = (timeSeconds * freqHz) % 1.0;
                if (phase < 0.0) phase += 1.0;
                if (phase >= 0.14) {
                    intensity = 0.0f;
                }
            }
        } else if (shutter > 10 && shutter < 250) {
            double freqHz = 1.0 + ((shutter - 10) / 245.0) * 11.0;
            double phase = (timeSeconds * freqHz) % 1.0;
            if (phase < 0.0) phase += 1.0;
            if (phase >= 0.25) {
                intensity = 0.0f;
            }
        }

        float beamAngle = (float) (fixture.beamAngle() > 0 ? fixture.beamAngle() : 28.0f);

        // Position in OpenGL world: Y is inverted (+Y is up in OpenGL, -Y was up in JavaFX)
        float wx = (float) fixture.transform().x();
        float wy = (float) -fixture.transform().y();
        float wz = (float) fixture.transform().z();
        Vector3f worldPos = new Vector3f(wx, wy, wz);

        // Calculate DMX Pan and Tilt rotation if moving head
        float dmxPan = 0;
        float dmxTilt = 0;
        if (fixture.type().isMovingHead()) {
            dmxPan = (float) ChannelMapping.calculatePanAngle(pan, panFine, 540.0, fixture.panInvert());
            dmxTilt = (float) ChannelMapping.calculateTiltAngle(tilt, tiltFine, 270.0, fixture.tiltInvert());
        }

        float totalYaw = (float) (fixture.transform().yaw() + dmxPan);
        float totalPitch = (float) (fixture.transform().pitch() + dmxTilt);

        // Rotate initial downwards beam vector (0, -1, 0)
        Matrix4f rotMat = new Matrix4f()
                .rotateY((float) Math.toRadians(totalYaw))
                .rotateX((float) Math.toRadians(-totalPitch));

        Vector3f direction = new Vector3f(0.0f, -1.0f, 0.0f);
        rotMat.transformDirection(direction);
        direction.normalize();

        // Floor collision calculation (floor at Y = 0.0)
        Vector3f floorHitPos = new Vector3f();
        float beamLength;
        float baseRadius;
        boolean hitsFloor;

        if (direction.y < -0.01f && wy > 0.001f) {
            float t = wy / -direction.y;
            float hitX = wx + direction.x * t;
            float hitZ = wz + direction.z * t;
            if (Math.abs(hitX) <= STAGE_HALF_WIDTH && Math.abs(hitZ) <= STAGE_HALF_DEPTH) {
                beamLength = Math.max(0.1f, t);
                floorHitPos.set(hitX, 0.005f, hitZ);
                baseRadius = (float) Math.tan(Math.toRadians(beamAngle * 0.5)) * beamLength;
                hitsFloor = true;
            } else {
                beamLength = VOID_STOP_DISTANCE;
                baseRadius = (float) Math.tan(Math.toRadians(beamAngle * 0.5)) * beamLength;
                hitsFloor = false;
            }
        } else {
            beamLength = VOID_STOP_DISTANCE;
            baseRadius = (float) Math.tan(Math.toRadians(beamAngle * 0.5)) * beamLength;
            hitsFloor = false;
        }

        return new LightState(
                worldPos,
                direction,
                color,
                floorHitPos,
                intensity,
                beamAngle,
                beamLength,
                baseRadius,
                totalYaw,
                totalPitch,
                hitsFloor
        );
    }
}
