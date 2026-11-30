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
}
