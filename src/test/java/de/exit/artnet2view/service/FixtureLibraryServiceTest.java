package de.exit.artnet2view.service;

import de.exit.artnet2view.core.fixture.ChannelType;
import de.exit.artnet2view.core.fixture.FixtureDefinition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FixtureLibraryServiceTest {

    @Test
    @DisplayName("Loads built-in fixtures including Generic Dimmer, Pars and Moving Heads")
    void shouldLoadBuiltinFixtures() {
        FixtureLibraryService service = new FixtureLibraryService();
        List<FixtureDefinition> definitions = service.getDefinitions();

        assertThat(definitions).isNotEmpty();
        assertThat(definitions.size()).isGreaterThanOrEqualTo(4);

        List<String> manufacturers = service.getManufacturers();
        assertThat(manufacturers).contains("Generic");

        List<FixtureDefinition> genericFixtures = service.getByManufacturer("Generic");
        assertThat(genericFixtures).extracting(FixtureDefinition::getModel)
                .contains("Dimmer", "RGB PAR", "RGBW PAR", "Moving Head Spot");
    }

    @Test
    @DisplayName("Filters definitions by search query")
    void shouldSearchDefinitions() {
        FixtureLibraryService service = new FixtureLibraryService();

        List<FixtureDefinition> searchResults = service.search("moving head");
        assertThat(searchResults).isNotEmpty();
        assertThat(searchResults.get(0).getModel()).containsIgnoringCase("moving head");

        List<FixtureDefinition> allResults = service.search("");
        assertThat(allResults).hasSize(service.getDefinitions().size());
    }

    @Test
    @DisplayName("Imports custom QXF stream and adds it to the library")
    void shouldImportCustomQxf() throws Exception {
        FixtureLibraryService service = new FixtureLibraryService();
        int initialCount = service.getDefinitions().size();

        String customQxf = """
                <?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE FixtureDefinition>
                <FixtureDefinition xmlns="http://www.qlcplus.org/FixtureDefinition">
                 <Creator><Name>Q</Name><Version>1</Version><Author>test</Author></Creator>
                 <Manufacturer>Stairville</Manufacturer>
                 <Model>MH-X50+</Model>
                 <Type>Moving Head</Type>
                 <Channel Name="Pan" Preset="PositionPan"/>
                 <Channel Name="Tilt" Preset="PositionTilt"/>
                 <Channel Name="Dimmer" Preset="IntensityMasterDimmer"/>
                 <Mode Name="Default">
                  <Channel Number="0">Pan</Channel>
                  <Channel Number="1">Tilt</Channel>
                  <Channel Number="2">Dimmer</Channel>
                 </Mode>
                </FixtureDefinition>
                """;

        ByteArrayInputStream in = new ByteArrayInputStream(customQxf.getBytes(StandardCharsets.UTF_8));
        FixtureDefinition imported = service.importFixture(in, "stairville-mhx50.qxf");

        assertThat(imported.getManufacturer()).isEqualTo("Stairville");
        assertThat(imported.getModel()).isEqualTo("MH-X50+");
        assertThat(service.getDefinitions()).hasSize(initialCount + 1);
        assertThat(service.getManufacturers()).contains("Stairville");
        assertThat(service.getByManufacturer("Stairville")).contains(imported);
    }

    @Test
    @DisplayName("Throws IllegalArgumentException for unsupported formats")
    void shouldRejectUnsupportedFormat() {
        FixtureLibraryService service = new FixtureLibraryService();
        ByteArrayInputStream in = new ByteArrayInputStream("{}".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> service.importFixture(in, "unknown.xyz"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported fixture format");
    }
}
