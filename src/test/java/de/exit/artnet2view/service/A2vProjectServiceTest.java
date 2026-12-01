package de.exit.artnet2view.service;

import de.exit.artnet2view.core.model.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for .a2v project file serialization and deserialization.
 */
class A2vProjectServiceTest {

    @Test
    @DisplayName("Should save and load .a2v project file preserving fixtures and trusses")
    void testSaveAndLoadA2vFile(@TempDir Path tempDir) throws IOException {
        A2vProjectService service = new A2vProjectService();

        RigProject original = new RigProject("Festival Main Stage");
        original.setDescription("Outdoor stage with 4 ZQ02040 moving heads and F34 trusses");

        TrussElement truss = new TrussElement(
                1L,
                TrussType.STRAIGHT_2M,
                new Transform3D(0.0, -3.5, 0.0, 0.0, 0.0, 0.0)
        );
        original.addTruss(truss);

        Fixture movingHead = new Fixture(
                10L,
                "UKing ZQ02040 Spot 1",
                FixtureType.MOVING_HEAD_ZQ02040,
                0,
                1,
                11,
                new Transform3D(-2.5, -3.5, 0.0, 0.0, 0.0, 0.0),
                false,
                true,
                6.0
        );
        original.addFixture(movingHead);

        File file = tempDir.resolve("test_stage.a2v").toFile();
        service.saveToFile(original, file);

        assertThat(file).exists();
        assertThat(file.length()).isGreaterThan(50);

        RigProject loaded = service.loadFromFile(file);

        assertThat(loaded.getName()).isEqualTo("Festival Main Stage");
        assertThat(loaded.getDescription()).isEqualTo("Outdoor stage with 4 ZQ02040 moving heads and F34 trusses");
        assertThat(loaded.getTrusses()).hasSize(1);
        assertThat(loaded.getTrusses().get(0).type()).isEqualTo(TrussType.STRAIGHT_2M);
        assertThat(loaded.getFixtures()).hasSize(1);

        Fixture loadedFixture = loaded.getFixtures().get(0);
        assertThat(loadedFixture.name()).isEqualTo("UKing ZQ02040 Spot 1");
        assertThat(loadedFixture.type()).isEqualTo(FixtureType.MOVING_HEAD_ZQ02040);
        assertThat(loadedFixture.startChannel()).isEqualTo(1);
        assertThat(loadedFixture.channelCount()).isEqualTo(11);
        assertThat(loadedFixture.tiltInvert()).isTrue();
    }

    @Test
    @DisplayName("Should save and load .a2v project file preserving custom DmxMode and ChannelDefinitions")
    void testSaveAndLoadProjectWithCustomDmxMode(@TempDir Path tempDir) throws IOException {
        A2vProjectService service = new A2vProjectService();

        RigProject original = new RigProject("Custom Fixture Stage");
        java.util.List<de.exit.artnet2view.core.fixture.ChannelDefinition> channels = java.util.List.of(
                new de.exit.artnet2view.core.fixture.ChannelDefinition(1, "Pan", de.exit.artnet2view.core.fixture.ChannelType.PAN, 128, false),
                new de.exit.artnet2view.core.fixture.ChannelDefinition(2, "Tilt", de.exit.artnet2view.core.fixture.ChannelType.TILT, 128, false),
                new de.exit.artnet2view.core.fixture.ChannelDefinition(3, "Dimmer", de.exit.artnet2view.core.fixture.ChannelType.DIMMER, 255, false)
        );
        de.exit.artnet2view.core.fixture.DmxMode mode = new de.exit.artnet2view.core.fixture.DmxMode("Standard 3CH", channels);

        Fixture customFixture = new Fixture(
                20L,
                "Custom Spot 1",
                FixtureType.MOVING_HEAD_SPOT,
                0,
                10,
                3,
                new Transform3D(1.0, 2.0, 3.0, 0.0, 0.0, 0.0),
                false,
                false,
                15.0,
                mode
        );
        original.addFixture(customFixture);

        File file = tempDir.resolve("custom_stage.a2v").toFile();
        service.saveToFile(original, file);

        assertThat(file).exists();

        RigProject loaded = service.loadFromFile(file);
        assertThat(loaded.getFixtures()).hasSize(1);
        Fixture loadedFix = loaded.getFixtures().get(0);
        assertThat(loadedFix.dmxMode()).isNotNull();
        assertThat(loadedFix.dmxMode().getName()).isEqualTo("Standard 3CH");
        assertThat(loadedFix.dmxMode().getChannels()).hasSize(3);
        assertThat(loadedFix.dmxMode().getChannels().get(0).name()).isEqualTo("Pan");
        assertThat(loadedFix.dmxMode().getChannels().get(0).type()).isEqualTo(de.exit.artnet2view.core.fixture.ChannelType.PAN);
        assertThat(loadedFix.isMovingHead()).isTrue();
    }

    @Test
    @DisplayName("Should successfully deserialize project JSON with DmxMode containing legacy/extra calculated fields")
    void testDeserializeLegacyJsonWithDmxModeCalculatedProperties(@TempDir Path tempDir) throws IOException {
        A2vProjectService service = new A2vProjectService();

        String legacyJson = """
                {
                  "format": "artnet2view",
                  "version": "1.0.2",
                  "name": "Legacy Project",
                  "description": "Legacy Test",
                  "createdAt": "2026-11-28T16:00:00Z",
                  "updatedAt": "2026-11-28T16:00:00Z",
                  "trusses": [],
                  "fixtures": [
                    {
                      "id": 101,
                      "name": "Legacy Spot",
                      "type": "MOVING_HEAD_ZQ02040",
                      "universe": 0,
                      "startChannel": 1,
                      "channelCount": 2,
                      "transform": { "x": 0.0, "y": 0.0, "z": 0.0, "rotX": 0.0, "rotY": 0.0, "rotZ": 0.0 },
                      "panInvert": false,
                      "tiltInvert": false,
                      "beamAngle": 6.0,
                      "dmxMode": {
                        "name": "2CH",
                        "channels": [
                          { "index": 1, "name": "Pan", "type": "PAN", "defaultValue": 128, "isFine": false },
                          { "index": 2, "name": "Tilt", "type": "TILT", "defaultValue": 128, "isFine": false }
                        ],
                        "channelCount": 2,
                        "panTilt": true
                      }
                    }
                  ]
                }
                """;

        File file = tempDir.resolve("legacy.a2v").toFile();
        java.nio.file.Files.writeString(file.toPath(), legacyJson);

        RigProject loaded = service.loadFromFile(file);
        assertThat(loaded.getName()).isEqualTo("Legacy Project");
        assertThat(loaded.getFixtures()).hasSize(1);
        Fixture fix = loaded.getFixtures().get(0);
        assertThat(fix.dmxMode()).isNotNull();
        assertThat(fix.dmxMode().getName()).isEqualTo("2CH");
        assertThat(fix.dmxMode().getChannelCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("Should create and serialize Sporthalle U-Truss project with 10 3-point trusses, 8 side PARs, 1 Gigastrobe and 12 front COBPARs")
    void testCreateSporthalleUTrussProject() throws IOException {
        A2vProjectService service = new A2vProjectService();
        RigProject project = A2vProjectService.createSporthalleUTrussProject();

        assertThat(project.getName()).isEqualTo("Sporthalle U-Traverse");
        assertThat(project.getTrusses()).hasSize(10);
        assertThat(project.getTrusses()).allMatch(t -> t.type().isThreePoint());
        assertThat(project.getFixtures()).hasSize(21);

        // Speichern in das Projektverzeichnis
        File outputFile = new File("sporthalle_u_traverse.a2v");
        service.saveToFile(project, outputFile);

        assertThat(outputFile).exists();
        assertThat(outputFile.length()).isGreaterThan(500);

        // Wieder laden und verifizieren
        RigProject reloaded = service.loadFromFile(outputFile);
        assertThat(reloaded.getTrusses()).hasSize(10);
        assertThat(reloaded.getFixtures()).hasSize(21);
        assertThat(reloaded.getFixtures().get(0).name()).isEqualTo("Cameo Flat Pro 7 (L1)");
        assertThat(reloaded.getFixtures().get(0).channelCount()).isEqualTo(5);
        assertThat(reloaded.getFixtures().get(0).startChannel()).isEqualTo(1);
        assertThat(reloaded.getFixtures().get(7).name()).isEqualTo("Cameo Flat Pro 7 (R4)");
        assertThat(reloaded.getFixtures().get(7).startChannel()).isEqualTo(36);
        assertThat(reloaded.getFixtures().get(8).name()).isEqualTo("EUROLIGHT - DMX-Gigastrobe");
        assertThat(reloaded.getFixtures().get(8).startChannel()).isEqualTo(41);
        assertThat(reloaded.getFixtures().get(9).name()).isEqualTo("INVOLIGHT - COBPAR65T (1)");
        assertThat(reloaded.getFixtures().get(20).name()).isEqualTo("INVOLIGHT - COBPAR65T (2)");

        // Auch Desktop und Template-Kopien aktualisieren
        File desktopFile = new File(System.getProperty("user.home"), "Desktop/sporthalle_u_traverse.a2v");
        service.saveToFile(project, desktopFile);

        File templateFile = new File("src/main/resources/de/exit/artnet2view/templates/sporthalle_u_traverse.a2v");
        if (templateFile.getParentFile().exists()) {
            service.saveToFile(project, templateFile);
        }
    }
}
