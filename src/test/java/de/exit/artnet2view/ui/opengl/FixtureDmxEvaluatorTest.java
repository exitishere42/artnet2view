package de.exit.artnet2view.ui.opengl;

import de.exit.artnet2view.core.artnet.DmxUniverseBuffer;
import de.exit.artnet2view.core.fixture.ChannelDefinition;
import de.exit.artnet2view.core.fixture.ChannelType;
import de.exit.artnet2view.core.fixture.DmxMode;
import de.exit.artnet2view.core.model.Fixture;
import de.exit.artnet2view.core.model.FixtureType;
import de.exit.artnet2view.core.model.Transform3D;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FixtureDmxEvaluator}.
 */
class FixtureDmxEvaluatorTest {

    @Test
    @DisplayName("Should correctly evaluate intensity and color for Cameo Flat Pro (5CH RGBWA) without master dimmer")
    void shouldEvaluateCameoFlatProWithoutMasterDimmer() {
        List<ChannelDefinition> channels = List.of(
                new ChannelDefinition(1, "Red", ChannelType.RED, 0, false),
                new ChannelDefinition(2, "Green", ChannelType.GREEN, 0, false),
                new ChannelDefinition(3, "Blue", ChannelType.BLUE, 0, false),
                new ChannelDefinition(4, "White", ChannelType.WHITE, 0, false),
                new ChannelDefinition(5, "Amber", ChannelType.AMBER, 0, false)
        );
        DmxMode mode = new DmxMode("5CH", channels);

        Fixture fixture = new Fixture(
                1L, "Cameo 1", FixtureType.LED_PAR, 0, 1, 5,
                new Transform3D(-6.50, -4.20, 2.0, 30.0, 90.0, 0.0),
                false, false, 30.0, mode
        );

        DmxUniverseBuffer buffer = new DmxUniverseBuffer();
        // Send Red=255, Green=128, Blue=0
        buffer.setChannel(0, 1, 255);
        buffer.setChannel(0, 2, 128);
        buffer.setChannel(0, 3, 0);

        FixtureDmxEvaluator.LightState state = FixtureDmxEvaluator.evaluate(fixture, buffer);

        // Intensity should be max(255, 128, 0) / 255.0 = 1.0
        assertThat(state.intensity()).isEqualTo(1.0f);
        // Color Red should be maxed
        assertThat(state.color().x).isGreaterThan(0.99f);
        // Color Green should be ~0.5
        assertThat(state.color().y).isBetween(0.48f, 0.52f);
    }

    @Test
    @DisplayName("Should invert Y coordinate so hanging fixtures are high above the floor")
    void shouldInvertYCoordinate() {
        Fixture fixture = new Fixture(
                1L, "Spot 1", FixtureType.LED_PAR, 0, 1, 5,
                new Transform3D(-6.50, -4.50, 2.0, 0.0, 0.0, 0.0),
                false, false, 30.0, null
        );

        FixtureDmxEvaluator.LightState state = FixtureDmxEvaluator.evaluate(fixture, null);

        // Model Y is -4.50m (JavaFX down). In OpenGL, world Y must be +4.50m (above floor)!
        assertThat(state.worldPos().y).isEqualTo(4.50f);
        assertThat(state.worldPos().x).isEqualTo(-6.50f);
        assertThat(state.worldPos().z).isEqualTo(2.0f);
    }

    @Test
    @DisplayName("Should calculate beam pointing towards the center of stage and floor for left-side fixture")
    void shouldCalculateCorrectBeamDirection() {
        List<ChannelDefinition> channels = List.of(
                new ChannelDefinition(1, "Red", ChannelType.RED, 0, false)
        );
        DmxMode mode = new DmxMode("1CH", channels);

        // Left-side fixture at X = -6.50m, pointing inwards towards center
        Fixture leftFixture = new Fixture(
                1L, "Left Cameo", FixtureType.LED_PAR, 0, 1, 1,
                new Transform3D(-6.50, -4.20, 2.0, 30.0, 90.0, 0.0),
                false, false, 30.0, mode
        );

        FixtureDmxEvaluator.LightState state = FixtureDmxEvaluator.evaluate(leftFixture, null);

        // Must point downwards toward floor (dy < 0)
        assertThat(state.direction().y).isLessThan(-0.5f);
        // Must point towards center of room (dx > 0 since it is at X = -6.50)
        assertThat(state.direction().x).isGreaterThan(0.2f);
        // Must hit the floor
        assertThat(state.hitsFloor()).isTrue();
        // Floor hit position must be further inward than the fixture itself
        assertThat(state.floorHitPos().x).isGreaterThan(-6.50f);
        assertThat(state.floorHitPos().y).isEqualTo(0.005f);
    }

    @Test
    @DisplayName("Warm white dimmer fixtures (COBPAR70WH, COBPAR100W, DuoBlind WW) emit 3200K warm white instead of cold white")
    void warmWhiteFixturesEmitWarmWhite() {
        DmxMode dimmerMode = new DmxMode("2 Channel", List.of(
                new ChannelDefinition(1, "Dimmer", ChannelType.DIMMER, 0, false),
                new ChannelDefinition(2, "Strobe", ChannelType.SHUTTER, 0, false)
        ));

        Fixture cob70 = new Fixture(1L, "INVOLIGHT - COBPAR70WH (1)", FixtureType.LED_PAR, 0, 1, 2,
                new Transform3D(0, -4.25, 0, 45, 0, 0), false, false, 60.0, dimmerMode);
        Fixture cob100 = new Fixture(2L, "INVOLIGHT - COBPAR100W (1)", FixtureType.LED_PAR, 0, 3, 2,
                new Transform3D(0, -4.25, 0, 45, 0, 0), false, false, 60.0, dimmerMode);
        Fixture gigastrobe = new Fixture(3L, "EUROLIGHT - DMX-Gigastrobe", FixtureType.LED_BAR, 0, 5, 2,
                new Transform3D(0, -4.72, 0, 75, 0, 0), false, false, 90.0, dimmerMode);

        DmxUniverseBuffer buffer = new DmxUniverseBuffer();
        buffer.setChannel(0, 1, 255);
        buffer.setChannel(0, 3, 255);
        buffer.setChannel(0, 5, 255);

        FixtureDmxEvaluator.LightState state70 = FixtureDmxEvaluator.evaluate(cob70, buffer);
        FixtureDmxEvaluator.LightState state100 = FixtureDmxEvaluator.evaluate(cob100, buffer);
        FixtureDmxEvaluator.LightState stateStrobe = FixtureDmxEvaluator.evaluate(gigastrobe, buffer);

        // Warm white 3200K: R > G > B (e.g. ~1.0, ~0.84, ~0.67)
        assertThat(state70.color().x).isGreaterThan(0.95f);
        assertThat(state70.color().y).isBetween(0.75f, 0.90f);
        assertThat(state70.color().z).isBetween(0.55f, 0.72f);

        assertThat(state100.color().x).isGreaterThan(0.95f);
        assertThat(state100.color().y).isBetween(0.75f, 0.90f);
        assertThat(state100.color().z).isBetween(0.55f, 0.72f);

        // Gigastrobe stays cool/neutral xenon white when flash rate > 10 during flash phase
        buffer.setChannel(0, 6, 255); // Dimmer = 255
        buffer.setChannel(0, 5, 128); // Flash rate = 128
        FixtureDmxEvaluator.LightState stateStrobeFlash = FixtureDmxEvaluator.evaluate(
                new Fixture(3L, "EUROLIGHT - DMX-Gigastrobe", FixtureType.LED_BAR, 0, 5, 2,
                        new Transform3D(0, -4.72, 0, 60, 0, 0), false, false, 50.0,
                        new DmxMode("2 Channel", List.of(
                                new ChannelDefinition(1, "Flash rate", ChannelType.SHUTTER, 0, false),
                                new ChannelDefinition(2, "Dimmer", ChannelType.DIMMER, 0, false)
                        ))),
                buffer,
                0.01
        );
        assertThat(stateStrobeFlash.intensity()).isGreaterThan(0.95f);
        assertThat(stateStrobeFlash.color().x).isGreaterThan(0.95f);
        assertThat(stateStrobeFlash.color().y).isGreaterThan(0.95f);
        assertThat(stateStrobeFlash.color().z).isGreaterThan(0.95f);
        assertThat(stateStrobeFlash.hitsFloor()).isTrue();
        assertThat(stateStrobeFlash.beamLength()).isGreaterThan(9.0f);
    }

    @Test
    @DisplayName("Beams reach the stage floor completely inside 28x18m bounds and stop when pointing into the void")
    void beamHitsFloorInsideStageAndStopsInVoid() {
        // 1. Beam pointing down within 28x18m stage (x=0, y=-4.5->+4.5, pitch=60 -> hitZ ~7.79m <= 9.0m)
        Fixture insideStage = new Fixture(11L, "Inside", FixtureType.LED_PAR, 0, 1, 3,
                new Transform3D(0.0, -4.5, 0.0, 60.0, 0.0, 0.0), false, false, 30.0, null);
        FixtureDmxEvaluator.LightState insideState = FixtureDmxEvaluator.evaluate(insideStage, null);
        assertThat(insideState.hitsFloor()).isTrue();
        assertThat(insideState.beamLength()).isGreaterThan(8.5f);

        // 2. Beam pointing past stage edge into the void (x=0, z=5.0, pitch=60 -> hitZ ~12.79m > 9.0m)
        Fixture outsideStage = new Fixture(12L, "Outside", FixtureType.LED_PAR, 0, 1, 3,
                new Transform3D(0.0, -4.5, 5.0, 60.0, 0.0, 0.0), false, false, 30.0, null);
        FixtureDmxEvaluator.LightState outsideState = FixtureDmxEvaluator.evaluate(outsideStage, null);
        assertThat(outsideState.hitsFloor()).isFalse();
        assertThat(outsideState.beamLength()).isEqualTo(FixtureDmxEvaluator.VOID_STOP_DISTANCE);

        // 3. Beam pointing upwards into the sky/void (pitch=120)
        Fixture skyward = new Fixture(13L, "Skyward", FixtureType.LED_PAR, 0, 1, 3,
                new Transform3D(0.0, -4.5, 0.0, 120.0, 0.0, 0.0), false, false, 30.0, null);
        FixtureDmxEvaluator.LightState skyState = FixtureDmxEvaluator.evaluate(skyward, null);
        assertThat(skyState.hitsFloor()).isFalse();
        assertThat(skyState.beamLength()).isEqualTo(FixtureDmxEvaluator.VOID_STOP_DISTANCE);
    }

    @Test
    @DisplayName("Gigastrobe stays dark at Flash rate 0 and pulses on/off at 1-12 Hz when Flash rate > 10")
    void gigastrobeFlashesAccordingToShutterChannel() {
        DmxMode strobeMode = new DmxMode("2 Channel", List.of(
                new ChannelDefinition(1, "Flash rate", ChannelType.SHUTTER, 0, false),
                new ChannelDefinition(2, "Dimmer", ChannelType.DIMMER, 0, false)
        ));
        Fixture gigastrobe = new Fixture(10L, "EUROLIGHT - DMX-Gigastrobe", FixtureType.LED_BAR, 0, 1, 2,
                new Transform3D(0, -4.72, 0, 60, 0, 0), false, false, 50.0, strobeMode);

        DmxUniverseBuffer buffer = new DmxUniverseBuffer();
        buffer.setChannel(0, 1, 0);   // Flash rate = 0 -> off
        buffer.setChannel(0, 2, 255); // Dimmer = 255

        FixtureDmxEvaluator.LightState idleState = FixtureDmxEvaluator.evaluate(gigastrobe, buffer, 0.01);
        assertThat(idleState.intensity()).isEqualTo(0.0f);

        // Set Flash rate = 132 (~6.5 Hz, period ~0.154s): flash on at t=0.005s, off at t=0.08s
        buffer.setChannel(0, 1, 132);
        FixtureDmxEvaluator.LightState flashOn = FixtureDmxEvaluator.evaluate(gigastrobe, buffer, 0.005);
        FixtureDmxEvaluator.LightState flashOff = FixtureDmxEvaluator.evaluate(gigastrobe, buffer, 0.08);

        assertThat(flashOn.intensity()).isEqualTo(1.0f);
        assertThat(flashOff.intensity()).isEqualTo(0.0f);
    }

    @Test
    @DisplayName("Non-strobe fixtures with shutter=255 (Shutter Open) do not flicker")
    void nonStrobeFixtureWithShutterOpenDoesNotFlicker() {
        DmxMode mode = new DmxMode("2 Channel", List.of(
                new ChannelDefinition(1, "Dimmer", ChannelType.DIMMER, 0, false),
                new ChannelDefinition(2, "Shutter", ChannelType.SHUTTER, 0, false)
        ));
        Fixture par = new Fixture(10L, "Cameo Studio PAR", FixtureType.LED_PAR, 0, 1, 2,
                new Transform3D(0, -4.0, 0, 0, 0, 0), false, false, 25.0, mode);

        DmxUniverseBuffer buffer = new DmxUniverseBuffer();
        buffer.setChannel(0, 1, 255); // Full dimmer
        buffer.setChannel(0, 2, 255); // Shutter Open

        FixtureDmxEvaluator.LightState t1 = FixtureDmxEvaluator.evaluate(par, buffer, 0.005);
        FixtureDmxEvaluator.LightState t2 = FixtureDmxEvaluator.evaluate(par, buffer, 0.05);
        FixtureDmxEvaluator.LightState t3 = FixtureDmxEvaluator.evaluate(par, buffer, 0.50);

        assertThat(t1.intensity()).isEqualTo(1.0f);
        assertThat(t2.intensity()).isEqualTo(1.0f);
        assertThat(t3.intensity()).isEqualTo(1.0f);
    }
}
