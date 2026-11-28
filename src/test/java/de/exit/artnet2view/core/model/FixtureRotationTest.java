package de.exit.artnet2view.core.model;

import de.exit.artnet2view.core.fixture.ChannelDefinition;
import de.exit.artnet2view.core.fixture.ChannelType;
import de.exit.artnet2view.core.fixture.DmxMode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests 3-axis rotation transformations and preset calculations for all fixture types.
 */
class FixtureRotationTest {

    @Test
    @DisplayName("3-axis rotation with yaw, pitch, and roll updates transform correctly")
    void test3AxisRotation() {
        Transform3D original = new Transform3D(1.0, 2.5, -0.5, 0.0, 0.0, 0.0);
        Transform3D rotated = original.withRotation(45.0, -90.0, 180.0);

        assertThat(rotated.x()).isEqualTo(1.0);
        assertThat(rotated.y()).isEqualTo(2.5);
        assertThat(rotated.z()).isEqualTo(-0.5);
        assertThat(rotated.pitch()).isEqualTo(45.0);
        assertThat(rotated.yaw()).isEqualTo(-90.0);
        assertThat(rotated.roll()).isEqualTo(180.0);
    }

    @Test
    @DisplayName("Quick presets for rotation (Unten, Front, Oben, Reset)")
    void testRotationPresets() {
        Transform3D current = new Transform3D(0.0, 3.0, 0.0, 30.0, 45.0, -20.0);

        // Preset Unten (0, 0, 0)
        Transform3D unten = current.withRotation(0.0, 0.0, 0.0);
        assertThat(unten.pitch()).isEqualTo(0.0);
        assertThat(unten.yaw()).isEqualTo(0.0);
        assertThat(unten.roll()).isEqualTo(0.0);

        // Preset Front (90, 0, 0)
        Transform3D front = current.withRotation(90.0, 0.0, 0.0);
        assertThat(front.pitch()).isEqualTo(90.0);
        assertThat(front.yaw()).isEqualTo(0.0);
        assertThat(front.roll()).isEqualTo(0.0);

        // Preset Oben (180, 0, 0)
        Transform3D oben = current.withRotation(180.0, 0.0, 0.0);
        assertThat(oben.pitch()).isEqualTo(180.0);
        assertThat(oben.yaw()).isEqualTo(0.0);
        assertThat(oben.roll()).isEqualTo(0.0);

        // Preset Reset (0, 0, 0)
        Transform3D reset = current.withRotation(0.0, 0.0, 0.0);
        assertThat(reset.pitch()).isEqualTo(0.0);
        assertThat(reset.yaw()).isEqualTo(0.0);
        assertThat(reset.roll()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("Rotating fixture preserves custom DmxMode")
    void testRotatingFixturePreservesDmxMode() {
        DmxMode mode = new DmxMode("4CH", List.of(
                new ChannelDefinition(0, "Red", ChannelType.RED, 0, false),
                new ChannelDefinition(1, "Green", ChannelType.GREEN, 0, false),
                new ChannelDefinition(2, "Blue", ChannelType.BLUE, 0, false),
                new ChannelDefinition(3, "Dimmer", ChannelType.DIMMER, 0, false)
        ));

        Fixture par = new Fixture(
                10L,
                "Cameo PAR",
                FixtureType.LED_PAR,
                0,
                1,
                4,
                Transform3D.ZERO,
                false,
                false,
                25.0,
                mode
        );

        Transform3D newTransform = par.transform().withRotation(45.0, 30.0, 15.0);
        Fixture rotated = par.withTransform(newTransform);

        assertThat(rotated.id()).isEqualTo(10L);
        assertThat(rotated.name()).isEqualTo("Cameo PAR");
        assertThat(rotated.type()).isEqualTo(FixtureType.LED_PAR);
        assertThat(rotated.dmxMode()).isSameAs(mode);
        assertThat(rotated.transform().pitch()).isEqualTo(45.0);
        assertThat(rotated.transform().yaw()).isEqualTo(30.0);
        assertThat(rotated.transform().roll()).isEqualTo(15.0);
    }
}
