package de.exit.artnet2view.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import de.exit.artnet2view.core.model.Fixture;
import de.exit.artnet2view.core.model.RigProject;
import de.exit.artnet2view.core.model.TrussElement;

import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Service for saving and loading ArtNet2View (.a2v) project files.
 */
public class A2vProjectService {

    public static final String FILE_EXTENSION = ".a2v";
    public static final String FILE_DESCRIPTION = "ArtNet2View Projekt (*.a2v)";

    private final ObjectMapper objectMapper;

    public A2vProjectService() {
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        this.objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        this.objectMapper.enable(SerializationFeature.INDENT_OUTPUT);
        this.objectMapper.configure(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    /**
     * Data Transfer Object for JSON serialization into .a2v file.
     */
    public record A2vProjectDto(
            String format,
            String version,
            String name,
            String description,
            Instant createdAt,
            Instant updatedAt,
            List<TrussElement> trusses,
            List<Fixture> fixtures
    ) {}

    /**
     * Saves a RigProject to a .a2v file.
     *
     * @param project the project to save
     * @param file    target .a2v file
     * @throws IOException if writing fails
     */
    public void saveToFile(RigProject project, File file) throws IOException {
        if (project == null) {
            throw new IllegalArgumentException("Project must not be null");
        }
        if (file == null) {
            throw new IllegalArgumentException("File must not be null");
        }

        A2vProjectDto dto = new A2vProjectDto(
                "artnet2view",
                "1.0.2",
                project.getName(),
                project.getDescription(),
                project.getCreatedAt(),
                project.getUpdatedAt(),
                new ArrayList<>(project.getTrusses()),
                new ArrayList<>(project.getFixtures())
        );

        objectMapper.writeValue(file, dto);
    }

    /**
     * Loads a RigProject from a .a2v file.
     *
     * @param file source .a2v file
     * @return loaded RigProject
     * @throws IOException if reading or parsing fails
     */
    public RigProject loadFromFile(File file) throws IOException {
        if (file == null || !file.exists()) {
            throw new IOException("File not found: " + file);
        }

        A2vProjectDto dto = objectMapper.readValue(file, A2vProjectDto.class);

        RigProject project = new RigProject(
                null,
                dto.name(),
                dto.description(),
                dto.createdAt() != null ? dto.createdAt() : Instant.now(),
                dto.updatedAt() != null ? dto.updatedAt() : Instant.now()
        );

        if (dto.trusses() != null) {
            for (TrussElement truss : dto.trusses()) {
                project.addTruss(truss);
            }
        }

        if (dto.fixtures() != null) {
            for (Fixture fix : dto.fixtures()) {
                project.addFixture(fix);
            }
        }

        return project;
    }

    /**
     * Erstellt ein maßstabsgetreues, vorbestücktes RigProject der rekonstruierten
     * Sporthallen-U-Traverse (13,00 m Front, 2x 4,50 m Schenkel) mit jeweils 4x Cameo Flat Pro 7
     * im 5-Kanal-Modus (RGBWA) an den beiden Seitenschenkeln.
     *
     * @return das fertige {@link RigProject}
     */
    public static RigProject createSporthalleUTrussProject() {
        RigProject project = new RigProject(
                null,
                "Sporthalle U-Traverse",
                "U-Traverse (13m x 4.5m) mit 8x Cameo Flat Pro 7 (5CH Modus) an den Seitenschenkeln",
                Instant.now(),
                Instant.now()
        );

        double hangHeight = -4.50; // 4.5 Meter über Bühnenboden

        // 1. Fronttraverse (13,00 m gesamt: 2x 3-Punkt-Ecke 0.5m + 4x 3-Punkt 3m)
        project.addTruss(new TrussElement(1L, de.exit.artnet2view.core.model.TrussType.TRI_CORNER_90, new de.exit.artnet2view.core.model.Transform3D(-6.25, hangHeight, 0.25, 0, 0, 0)));
        project.addTruss(new TrussElement(2L, de.exit.artnet2view.core.model.TrussType.TRI_STRAIGHT_3M, new de.exit.artnet2view.core.model.Transform3D(-4.50, hangHeight, 0.00, 0, 0, 0)));
        project.addTruss(new TrussElement(3L, de.exit.artnet2view.core.model.TrussType.TRI_STRAIGHT_3M, new de.exit.artnet2view.core.model.Transform3D(-1.50, hangHeight, 0.00, 0, 0, 0)));
        project.addTruss(new TrussElement(4L, de.exit.artnet2view.core.model.TrussType.TRI_STRAIGHT_3M, new de.exit.artnet2view.core.model.Transform3D(1.50, hangHeight, 0.00, 0, 0, 0)));
        project.addTruss(new TrussElement(5L, de.exit.artnet2view.core.model.TrussType.TRI_STRAIGHT_3M, new de.exit.artnet2view.core.model.Transform3D(4.50, hangHeight, 0.00, 0, 0, 0)));
        project.addTruss(new TrussElement(6L, de.exit.artnet2view.core.model.TrussType.TRI_CORNER_90, new de.exit.artnet2view.core.model.Transform3D(6.25, hangHeight, 0.25, 0, -90, 0)));

        // 2. Linker Seitenschenkel (4,50 m gesamt: 0.5m Ecke + 2x 2m)
        project.addTruss(new TrussElement(7L, de.exit.artnet2view.core.model.TrussType.TRI_STRAIGHT_2M, new de.exit.artnet2view.core.model.Transform3D(-6.50, hangHeight, 1.50, 0, 90, 0)));
        project.addTruss(new TrussElement(8L, de.exit.artnet2view.core.model.TrussType.TRI_STRAIGHT_2M, new de.exit.artnet2view.core.model.Transform3D(-6.50, hangHeight, 3.50, 0, 90, 0)));

        // 3. Rechter Seitenschenkel (4,50 m gesamt: 0.5m Ecke + 2x 2m)
        project.addTruss(new TrussElement(9L, de.exit.artnet2view.core.model.TrussType.TRI_STRAIGHT_2M, new de.exit.artnet2view.core.model.Transform3D(6.50, hangHeight, 1.50, 0, 90, 0)));
        project.addTruss(new TrussElement(10L, de.exit.artnet2view.core.model.TrussType.TRI_STRAIGHT_2M, new de.exit.artnet2view.core.model.Transform3D(6.50, hangHeight, 3.50, 0, 90, 0)));

        // Cameo Flat Pro 7 DMX-Modus (5CH: Red, Green, Blue, White, Amber)
        java.util.List<de.exit.artnet2view.core.fixture.ChannelDefinition> channels = java.util.List.of(
                new de.exit.artnet2view.core.fixture.ChannelDefinition(1, "Red", de.exit.artnet2view.core.fixture.ChannelType.RED, 0, false),
                new de.exit.artnet2view.core.fixture.ChannelDefinition(2, "Green", de.exit.artnet2view.core.fixture.ChannelType.GREEN, 0, false),
                new de.exit.artnet2view.core.fixture.ChannelDefinition(3, "Blue", de.exit.artnet2view.core.fixture.ChannelType.BLUE, 0, false),
                new de.exit.artnet2view.core.fixture.ChannelDefinition(4, "White", de.exit.artnet2view.core.fixture.ChannelType.WHITE, 0, false),
                new de.exit.artnet2view.core.fixture.ChannelDefinition(5, "Amber", de.exit.artnet2view.core.fixture.ChannelType.AMBER, 0, false)
        );
        de.exit.artnet2view.core.fixture.DmxMode cameo5ChMode = new de.exit.artnet2view.core.fixture.DmxMode("5CH", channels);

        // 4. Bestückung: 4x Cameo Flat Pro 7 am linken Schenkel (leuchten nach innen in Richtung Spielfeld)
        double[] zPositions = {1.00, 2.00, 3.00, 4.00};
        for (int i = 0; i < 4; i++) {
            long fixId = 101L + i;
            int startCh = 1 + (i * 5); // 1, 6, 11, 16
            Fixture fixL = new Fixture(
                    fixId,
                    "Cameo Flat Pro 7 (L" + (i + 1) + ")",
                    de.exit.artnet2view.core.model.FixtureType.LED_PAR,
                    0,
                    startCh,
                    5,
                    new de.exit.artnet2view.core.model.Transform3D(-6.50, hangHeight + 0.30, zPositions[i], 30.0, 90.0, 0.0),
                    false,
                    false,
                    30.0,
                    cameo5ChMode
            );
            project.addFixture(fixL);
        }

        // 5. Bestückung: 4x Cameo Flat Pro 7 am rechten Schenkel (leuchten nach innen in Richtung Spielfeld)
        for (int i = 0; i < 4; i++) {
            long fixId = 201L + i;
            int startCh = 21 + (i * 5); // 21, 26, 31, 36
            Fixture fixR = new Fixture(
                    fixId,
                    "Cameo Flat Pro 7 (R" + (i + 1) + ")",
                    de.exit.artnet2view.core.model.FixtureType.LED_PAR,
                    0,
                    startCh,
                    5,
                    new de.exit.artnet2view.core.model.Transform3D(6.50, hangHeight + 0.30, zPositions[i], 30.0, -90.0, 0.0),
                    false,
                    false,
                    30.0,
                    cameo5ChMode
            );
            project.addFixture(fixR);
        }

        // 6. Fronttraverse Mitte oben: EUROLIGHT DMX-Gigastrobe (2CH: Flash Rate, Dimmer)
        de.exit.artnet2view.core.fixture.DmxMode gigastrobeMode = new de.exit.artnet2view.core.fixture.DmxMode("2 Channel", java.util.List.of(
                new de.exit.artnet2view.core.fixture.ChannelDefinition(1, "Flash rate", de.exit.artnet2view.core.fixture.ChannelType.SHUTTER, 0, false),
                new de.exit.artnet2view.core.fixture.ChannelDefinition(2, "Dimmer", de.exit.artnet2view.core.fixture.ChannelType.DIMMER, 0, false)
        ));
        project.addFixture(new Fixture(
                301L,
                "EUROLIGHT - DMX-Gigastrobe",
                de.exit.artnet2view.core.model.FixtureType.LED_BAR,
                0,
                41,
                2,
                new de.exit.artnet2view.core.model.Transform3D(0.0, hangHeight - 0.22, 0.0, 60.0, 0.0, 0.0),
                false,
                false,
                50.0,
                gigastrobeMode
        ));

        // 7. Fronttraverse unten (12 Scheinwerfer exakt symmetrisch von links nach rechts)
        de.exit.artnet2view.core.fixture.DmxMode cobWhite2Ch = new de.exit.artnet2view.core.fixture.DmxMode("2 Channel", java.util.List.of(
                new de.exit.artnet2view.core.fixture.ChannelDefinition(1, "Dimmer", de.exit.artnet2view.core.fixture.ChannelType.DIMMER, 0, false),
                new de.exit.artnet2view.core.fixture.ChannelDefinition(2, "Strobe", de.exit.artnet2view.core.fixture.ChannelType.SHUTTER, 0, false)
        ));
        de.exit.artnet2view.core.fixture.DmxMode cob100w3Ch = new de.exit.artnet2view.core.fixture.DmxMode("3 Channel", java.util.List.of(
                new de.exit.artnet2view.core.fixture.ChannelDefinition(1, "Dimmer", de.exit.artnet2view.core.fixture.ChannelType.DIMMER, 0, false),
                new de.exit.artnet2view.core.fixture.ChannelDefinition(2, "Dimmer Delay", de.exit.artnet2view.core.fixture.ChannelType.SPEED, 0, false),
                new de.exit.artnet2view.core.fixture.ChannelDefinition(3, "Strobe", de.exit.artnet2view.core.fixture.ChannelType.SHUTTER, 0, false)
        ));
        de.exit.artnet2view.core.fixture.DmxMode cobRgb6Ch = new de.exit.artnet2view.core.fixture.DmxMode("6 Channel", java.util.List.of(
                new de.exit.artnet2view.core.fixture.ChannelDefinition(1, "Master Dimmer", de.exit.artnet2view.core.fixture.ChannelType.DIMMER, 0, false),
                new de.exit.artnet2view.core.fixture.ChannelDefinition(2, "Red", de.exit.artnet2view.core.fixture.ChannelType.RED, 0, false),
                new de.exit.artnet2view.core.fixture.ChannelDefinition(3, "Green", de.exit.artnet2view.core.fixture.ChannelType.GREEN, 0, false),
                new de.exit.artnet2view.core.fixture.ChannelDefinition(4, "Blue", de.exit.artnet2view.core.fixture.ChannelType.BLUE, 0, false),
                new de.exit.artnet2view.core.fixture.ChannelDefinition(5, "Strobe", de.exit.artnet2view.core.fixture.ChannelType.SHUTTER, 0, false),
                new de.exit.artnet2view.core.fixture.ChannelDefinition(6, "Internal Programs", de.exit.artnet2view.core.fixture.ChannelType.EFFECT, 0, false)
        ));

        record FrontSpotSpec(double x, String name, de.exit.artnet2view.core.fixture.DmxMode mode, int startCh, double pitch, double beamAngle) {}
        java.util.List<FrontSpotSpec> frontSpots = java.util.List.of(
                new FrontSpotSpec(-5.70, "INVOLIGHT - COBPAR65T (1)", cobRgb6Ch, 43, 45.0, 38.0),
                new FrontSpotSpec(-5.00, "INVOLIGHT - COBPAR70WH (1)", cobWhite2Ch, 49, 45.0, 38.0),
                new FrontSpotSpec(-4.15, "INVOLIGHT - COBPAR90T/BK (1)", cobRgb6Ch, 51, 45.0, 38.0),
                new FrontSpotSpec(-3.10, "INVOLIGHT - COBPAR100W (1)", cob100w3Ch, 57, 45.0, 42.0),
                new FrontSpotSpec(-2.00, "INVOLIGHT - COBPAR90T/BK (2)", cobRgb6Ch, 60, 45.0, 38.0),
                new FrontSpotSpec(-0.80, "INVOLIGHT - COBPAR70WH (2)", cobWhite2Ch, 66, 40.0, 38.0),
                new FrontSpotSpec(0.10, "INVOLIGHT - COBPAR70WH (3)", cobWhite2Ch, 68, 40.0, 38.0),
                new FrontSpotSpec(1.30, "INVOLIGHT - COBPAR90T/BK (3)", cobRgb6Ch, 70, 45.0, 38.0),
                new FrontSpotSpec(2.50, "INVOLIGHT - COBPAR100W (2)", cob100w3Ch, 76, 45.0, 42.0),
                new FrontSpotSpec(3.60, "INVOLIGHT - COBPAR90T/BK (4)", cobRgb6Ch, 79, 45.0, 38.0),
                new FrontSpotSpec(4.70, "INVOLIGHT - COBPAR70WH (4)", cobWhite2Ch, 85, 45.0, 38.0),
                new FrontSpotSpec(5.65, "INVOLIGHT - COBPAR65T (2)", cobRgb6Ch, 87, 45.0, 38.0)
        );
        for (int i = 0; i < frontSpots.size(); i++) {
            FrontSpotSpec spec = frontSpots.get(i);
            project.addFixture(new Fixture(
                    302L + i,
                    spec.name(),
                    de.exit.artnet2view.core.model.FixtureType.LED_PAR,
                    0,
                    spec.startCh(),
                    spec.mode().getChannelCount(),
                    new de.exit.artnet2view.core.model.Transform3D(spec.x(), hangHeight + 0.25, 0.0, spec.pitch(), 0.0, 0.0),
                    false,
                    false,
                    spec.beamAngle(),
                    spec.mode()
            ));
        }

        return project;
    }
}
