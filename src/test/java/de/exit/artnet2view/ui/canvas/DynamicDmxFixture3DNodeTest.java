package de.exit.artnet2view.ui.canvas;

import de.exit.artnet2view.core.fixture.ChannelDefinition;
import de.exit.artnet2view.core.fixture.ChannelType;
import de.exit.artnet2view.core.fixture.DmxMode;
import de.exit.artnet2view.core.model.Fixture;
import de.exit.artnet2view.core.model.FixtureType;
import de.exit.artnet2view.core.model.Transform3D;
import javafx.application.Platform;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DynamicDmxFixture3DNodeTest {

    @BeforeAll
    static void initJavaFX() {
        try {
            Platform.startup(() -> {});
        } catch (IllegalStateException ignored) {
            // Already initialized
        }
    }

    @Test
    @DisplayName("Fixture3DNode applies dynamic DMX mode channels correctly")
    void testDynamicDmxApplication() {
        DmxMode mode = new DmxMode("Custom-MH", List.of(
                new ChannelDefinition(0, "Pan", ChannelType.PAN, 0, false),
                new ChannelDefinition(1, "Tilt", ChannelType.TILT, 0, false),
                new ChannelDefinition(2, "Dimmer", ChannelType.DIMMER, 0, false),
                new ChannelDefinition(3, "Shutter", ChannelType.SHUTTER, 0, false),
                new ChannelDefinition(4, "Red", ChannelType.RED, 0, false),
                new ChannelDefinition(5, "Green", ChannelType.GREEN, 0, false),
                new ChannelDefinition(6, "Blue", ChannelType.BLUE, 0, false),
                new ChannelDefinition(7, "White", ChannelType.WHITE, 0, false)
        ));

        Fixture fixture = new Fixture(
                1L,
                "Custom Spot 1",
                FixtureType.MOVING_HEAD_SPOT,
                0,
                1,
                8,
                Transform3D.ZERO,
                false,
                false,
                15.0,
                mode
        );

        Fixture3DNode node = new Fixture3DNode(fixture, null);

        byte[] dmx = new byte[512];
        dmx[0] = (byte) 128; // Pan center
        dmx[1] = (byte) 64;  // Tilt
        dmx[2] = (byte) 255; // Dimmer full
        dmx[3] = (byte) 0;   // Open shutter
        dmx[4] = (byte) 255; // Red full
        dmx[5] = (byte) 128; // Green half
        dmx[6] = (byte) 0;   // Blue
        dmx[7] = (byte) 0;   // White

        boolean mutated = node.applyDmx(dmx);
        assertThat(mutated).isTrue();

        // Repeating identical DMX packet should dirty-check and return false
        boolean repeated = node.applyDmx(dmx);
        assertThat(repeated).isFalse();

        // Changing Dimmer should return true
        dmx[2] = (byte) 0;
        boolean dimmed = node.applyDmx(dmx);
        assertThat(dimmed).isTrue();
    }
}
