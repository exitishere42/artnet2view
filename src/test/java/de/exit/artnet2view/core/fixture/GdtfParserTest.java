package de.exit.artnet2view.core.fixture;

import de.exit.artnet2view.core.fixture.parser.GdtfParser;
import de.exit.artnet2view.core.model.FixtureType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GdtfParserTest {

    private final GdtfParser parser = new GdtfParser();

    @Test
    @DisplayName("Supports .gdtf extension case-insensitively")
    void shouldSupportGdtfExtension() {
        assertThat(parser.supports("fixture.gdtf")).isTrue();
        assertThat(parser.supports("fixture.GDTF")).isTrue();
        assertThat(parser.supports("fixture.qxf")).isFalse();
    }

    @Test
    @DisplayName("Parses valid GDTF ZIP archive containing description.xml")
    void shouldParseValidGdtfZip() throws Exception {
        String descriptionXml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <GDTF DataVersion="1.2">
                    <FixtureType Name="Opus SP5" Manufacturer="Cameo">
                        <DMXModes>
                            <DMXMode Name="Standard 18CH">
                                <DMXChannels>
                                    <DMXChannel Offset="1" Geometry="Head">
                                        <LogicalChannel Attribute="Pan"/>
                                    </DMXChannel>
                                    <DMXChannel Offset="2" Geometry="Head">
                                        <LogicalChannel Attribute="PanFine"/>
                                    </DMXChannel>
                                    <DMXChannel Offset="3" Geometry="Head">
                                        <LogicalChannel Attribute="Tilt"/>
                                    </DMXChannel>
                                    <DMXChannel Offset="4" Geometry="Head">
                                        <LogicalChannel Attribute="TiltFine"/>
                                    </DMXChannel>
                                    <DMXChannel Offset="5" Geometry="Beam">
                                        <LogicalChannel Attribute="Dimmer"/>
                                    </DMXChannel>
                                    <DMXChannel Offset="6" Geometry="Beam">
                                        <LogicalChannel Attribute="Shutter"/>
                                    </DMXChannel>
                                </DMXChannels>
                            </DMXMode>
                        </DMXModes>
                    </FixtureType>
                </GDTF>
                """;

        ByteArrayOutputStream zipBytes = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(zipBytes)) {
            ZipEntry entry = new ZipEntry("description.xml");
            zos.putNextEntry(entry);
            zos.write(descriptionXml.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }

        ByteArrayInputStream in = new ByteArrayInputStream(zipBytes.toByteArray());
        FixtureDefinition def = parser.parse(in, "cameo-opus.gdtf");

        assertThat(def.getManufacturer()).isEqualTo("Cameo");
        assertThat(def.getModel()).isEqualTo("Opus SP5");
        assertThat(def.getFixtureType()).isEqualTo(FixtureType.MOVING_HEAD_SPOT);
        assertThat(def.getModes()).hasSize(1);

        DmxMode mode = def.getDefaultMode();
        assertThat(mode.getName()).isEqualTo("Standard 18CH");
        assertThat(mode.getChannelCount()).isEqualTo(6);
        assertThat(mode.getChannels().get(0).type()).isEqualTo(ChannelType.PAN);
        assertThat(mode.getChannels().get(1).type()).isEqualTo(ChannelType.PAN_FINE);
        assertThat(mode.getChannels().get(2).type()).isEqualTo(ChannelType.TILT);
        assertThat(mode.getChannels().get(3).type()).isEqualTo(ChannelType.TILT_FINE);
        assertThat(mode.getChannels().get(4).type()).isEqualTo(ChannelType.DIMMER);
        assertThat(mode.getChannels().get(5).type()).isEqualTo(ChannelType.SHUTTER);
    }

    @Test
    @DisplayName("Throws IllegalArgumentException if description.xml is missing")
    void shouldRejectZipWithoutDescriptionXml() throws Exception {
        ByteArrayOutputStream zipBytes = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(zipBytes)) {
            ZipEntry entry = new ZipEntry("other.xml");
            zos.putNextEntry(entry);
            zos.write("<dummy/>".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }

        ByteArrayInputStream in = new ByteArrayInputStream(zipBytes.toByteArray());
        assertThatThrownBy(() -> parser.parse(in, "corrupt.gdtf"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Missing 'description.xml'");
    }
}
