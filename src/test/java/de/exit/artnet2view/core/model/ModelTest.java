package de.exit.artnet2view.core.model;

import de.exit.artnet2view.core.fixture.ChannelDefinition;
import de.exit.artnet2view.core.fixture.ChannelType;
import de.exit.artnet2view.core.fixture.DmxMode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link Transform3D} and {@link Fixture}.
 */
class ModelTest {

    @Test
    @DisplayName("Transform3D coordinates and rotations")
    void testTransform3D() {
        Transform3D t = new Transform3D(1.5, 2.0, -3.2, 45.0, 90.0, 0.0);
        assertThat(t.x()).isEqualTo(1.5);
        assertThat(t.y()).isEqualTo(2.0);
        assertThat(t.z()).isEqualTo(-3.2);
        assertThat(t.pitch()).isEqualTo(45.0);
        assertThat(t.yaw()).isEqualTo(90.0);
        assertThat(t.roll()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("Fixture validation and channel calculations")
    void testFixtureValidation() {
        Fixture f = new Fixture(
                1L,
                "Spot 1",
                FixtureType.MOVING_HEAD_SPOT,
                0,
                1,
                16,
                Transform3D.ZERO,
                false,
                false,
                15.0
        );

        assertThat(f.universe()).isEqualTo(0);
        assertThat(f.startChannel()).isEqualTo(1);
        assertThat(f.channelCount()).isEqualTo(16);
        assertThat(f.endChannel()).isEqualTo(16);
        assertThat(f.isMovingHead()).isTrue();
        assertThat(f.dmxMode()).isNull();
    }

    @Test
    @DisplayName("Fixture with custom DmxMode")
    void testFixtureWithDmxMode() {
        DmxMode mode = new DmxMode("7CH", List.of(
                new ChannelDefinition(0, "Pan", ChannelType.PAN, 0, false),
                new ChannelDefinition(1, "Tilt", ChannelType.TILT, 0, false),
                new ChannelDefinition(2, "Dimmer", ChannelType.DIMMER, 0, false),
                new ChannelDefinition(3, "Red", ChannelType.RED, 0, false),
                new ChannelDefinition(4, "Green", ChannelType.GREEN, 0, false),
                new ChannelDefinition(5, "Blue", ChannelType.BLUE, 0, false),
                new ChannelDefinition(6, "White", ChannelType.WHITE, 0, false)
        ));

        Fixture f = new Fixture(
                2L,
                "Custom Spot",
                FixtureType.MOVING_HEAD_SPOT,
                1,
                10,
                7,
                Transform3D.ZERO,
                false,
                false,
                12.0,
                mode
        );

        assertThat(f.universe()).isEqualTo(1);
        assertThat(f.startChannel()).isEqualTo(10);
        assertThat(f.channelCount()).isEqualTo(7);
        assertThat(f.endChannel()).isEqualTo(16);
        assertThat(f.dmxMode()).isNotNull();
        assertThat(f.isMovingHead()).isTrue();

        Fixture moved = f.withTransform(new Transform3D(1, 2, 3, 0, 0, 0));
        assertThat(moved.dmxMode()).isEqualTo(mode);
        assertThat(moved.transform().x()).isEqualTo(1.0);
    }

    @Test
    @DisplayName("Fixture with invalid DMX address throws IllegalArgumentException")
    void testInvalidFixtureThrows() {
        assertThatThrownBy(() -> new Fixture(
                1L,
                "Invalid Spot",
                FixtureType.MOVING_HEAD_SPOT,
                0,
                510,
                16, // 510 + 16 - 1 = 525 > 512!
                Transform3D.ZERO,
                false,
                false,
                15.0
        )).isInstanceOf(IllegalArgumentException.class);
    }
}
