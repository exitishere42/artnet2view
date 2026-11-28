package de.exit.artnet2view.core.fixture;

import de.exit.artnet2view.core.fixture.parser.QxfParser;
import de.exit.artnet2view.core.model.FixtureType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QxfParserTest {

    private final QxfParser parser = new QxfParser();

    @Test
    @DisplayName("Supports .qxf extension case-insensitively")
    void shouldSupportQxfExtension() {
        assertThat(parser.supports("stairville-mhx50.qxf")).isTrue();
        assertThat(parser.supports("stairville-mhx50.QXF")).isTrue();
        assertThat(parser.supports("fixture.gdtf")).isFalse();
    }

    @Test
    @DisplayName("Parses valid QLC+ QXF XML fixture definition")
    void shouldParseValidQxfXml() throws Exception {
        String xml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE FixtureDefinition>
                <FixtureDefinition xmlns="http://www.qlcplus.org/FixtureDefinition">
                 <Creator>
                  <Name>Q Light Controller Plus</Name>
                  <Version>4.12.7</Version>
                  <Author>test</Author>
                 </Creator>
                 <Manufacturer>Showtec</Manufacturer>
                 <Model>Phantom 50 LED</Model>
                 <Type>Moving Head</Type>
                 <Channel Name="Pan" Preset="PositionPan"/>
                 <Channel Name="Pan Fine" Preset="PositionPanFine"/>
                 <Channel Name="Tilt" Preset="PositionTilt"/>
                 <Channel Name="Tilt Fine" Preset="PositionTiltFine"/>
                 <Channel Name="Pan/Tilt Speed" Preset="SpeedPanTiltFastSlow"/>
                 <Channel Name="Color Wheel" Preset="ColorWheel"/>
                 <Channel Name="Shutter" Preset="ShutterStrobeSlowFast"/>
                 <Channel Name="Dimmer" Preset="IntensityMasterDimmer"/>
                 <Mode Name="11 Channel">
                  <Channel Number="0">Pan</Channel>
                  <Channel Number="1">Pan Fine</Channel>
                  <Channel Number="2">Tilt</Channel>
                  <Channel Number="3">Tilt Fine</Channel>
                  <Channel Number="4">Pan/Tilt Speed</Channel>
                  <Channel Number="5">Color Wheel</Channel>
                  <Channel Number="6">Shutter</Channel>
                  <Channel Number="7">Dimmer</Channel>
                 </Mode>
                </FixtureDefinition>
                """;

        ByteArrayInputStream in = new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8));
        FixtureDefinition def = parser.parse(in, "phantom50.qxf");

        assertThat(def.getManufacturer()).isEqualTo("Showtec");
        assertThat(def.getModel()).isEqualTo("Phantom 50 LED");
        assertThat(def.getFixtureType()).isEqualTo(FixtureType.MOVING_HEAD_SPOT);
        assertThat(def.getModes()).hasSize(1);

        DmxMode mode = def.getDefaultMode();
        assertThat(mode.getName()).isEqualTo("11 Channel");
        assertThat(mode.getChannelCount()).isEqualTo(8);

        assertThat(mode.getChannels().get(0).type()).isEqualTo(ChannelType.PAN);
        assertThat(mode.getChannels().get(1).type()).isEqualTo(ChannelType.PAN_FINE);
        assertThat(mode.getChannels().get(2).type()).isEqualTo(ChannelType.TILT);
        assertThat(mode.getChannels().get(3).type()).isEqualTo(ChannelType.TILT_FINE);
        assertThat(mode.getChannels().get(7).type()).isEqualTo(ChannelType.DIMMER);
    }

    @Test
    @DisplayName("Throws IllegalArgumentException on invalid XML root")
    void shouldRejectInvalidXml() {
        String invalidXml = "<InvalidRoot></InvalidRoot>";
        ByteArrayInputStream in = new ByteArrayInputStream(invalidXml.getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> parser.parse(in, "invalid.qxf"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
