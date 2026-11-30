package de.exit.artnet2view.ui.canvas;

import de.exit.artnet2view.core.model.Fixture;
import de.exit.artnet2view.core.model.FixtureType;
import de.exit.artnet2view.core.model.Transform3D;
import javafx.scene.SpotLight;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Unit tests verifying real 3D SpotLight source integration in Fixture3DNode.
 */
class Fixture3DSpotLightTest {

    @Test
    @DisplayName("Fixture3DNode creates SpotLight matching beam angle and initial off state")
    void testSpotLightCreationAndAngles() {
        Fixture fix = new Fixture(
                1L, "Cameo 30deg", FixtureType.LED_PAR,
                0, 1, 5, new Transform3D(0.0, -4.0, 0.0, 0.0, 0.0, 0.0),
                false, false, 30.0
        );
        Fixture3DNode node = new Fixture3DNode(fix, null);
        SpotLight spot = node.getSpotLight();

        assertThat(spot).isNotNull();
        assertThat(spot.getOuterAngle()).isCloseTo(15.0, within(0.1));
        assertThat(spot.getInnerAngle()).isCloseTo(7.5, within(0.1));
        // Default when fixture is unlit should be off
        assertThat(spot.isLightOn()).isFalse();
    }

    @Test
    @DisplayName("SpotLight turns on and synchronizes color and dimmer with DMX buffer")
    void testSpotLightDmxSync() {
        Fixture fix = new Fixture(
                2L, "RGB PAR", FixtureType.LED_PAR,
                0, 1, 8, new Transform3D(0.0, -4.0, 0.0, 0.0, 0.0, 0.0),
                false, false, 25.0
        );
        Fixture3DNode node = new Fixture3DNode(fix, null);
        SpotLight spot = node.getSpotLight();

        byte[] dmx = new byte[512];
        dmx[0] = (byte) 255; // Dimmer full
        dmx[1] = (byte) 0;   // Strobe off
        dmx[2] = (byte) 255; // Red full
        dmx[3] = (byte) 0;   // Green
        dmx[4] = (byte) 128; // Blue half

        node.applyDmx(dmx);

        assertThat(spot.isLightOn()).isTrue();
        Color c = spot.getColor();
        assertThat(c.getRed()).isCloseTo(1.0, within(0.05));
        assertThat(c.getGreen()).isCloseTo(0.0, within(0.05));
        assertThat(c.getBlue()).isCloseTo(0.5, within(0.05));

        // When dimmer returns to 0, light is turned off
        dmx[0] = 0;
        node.applyDmx(dmx);
        assertThat(spot.isLightOn()).isFalse();
    }

    @Test
    @DisplayName("Real SpotLight can be globally toggled on or off")
    void testSpotLightToggle() {
        Fixture fix = new Fixture(
                3L, "Toggle PAR", FixtureType.LED_PAR,
                0, 1, 5, new Transform3D(0.0, -4.0, 0.0, 0.0, 0.0, 0.0),
                false, false, 30.0
        );
        Fixture3DNode node = new Fixture3DNode(fix, null);
        SpotLight spot = node.getSpotLight();

        byte[] dmx = new byte[512];
        dmx[0] = (byte) 255; // Dimmer
        dmx[1] = 0;          // Strobe off
        dmx[2] = (byte) 255; // Red
        node.applyDmx(dmx);
        assertThat(spot.isLightOn()).isTrue();

        // Disable real spotlight
        node.setRealSpotLightEnabled(false);
        assertThat(spot.isLightOn()).isFalse();

        // Re-enable real spotlight
        node.setRealSpotLightEnabled(true);
        node.applyDmx(dmx);
        assertThat(spot.isLightOn()).isTrue();
    }
}
