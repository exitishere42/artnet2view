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
     * Sporthallen-U-Traverse (13,00 m Front, 2x 4,50 m Schenkel, 24x LED PAR Scheinwerfer).
     *
     * @return das fertige {@link RigProject}
     */
    public static RigProject createSporthalleUTrussProject() {
        RigProject project = new RigProject(
                null,
                "Sporthalle U-Traverse",
                "Maßstabsgetreue U-Traverse (13m x 4.5m) mit 24x LED PAR im 50cm-Raster",
                Instant.now(),
                Instant.now()
        );

        double hangHeight = -4.50; // 4.5 Meter über Bühnenboden

        // 1. Fronttraverse (13,00 m gesamt: 2x Ecke 0.5m + 4x 3m)
        project.addTruss(new TrussElement(1L, de.exit.artnet2view.core.model.TrussType.CORNER_90, new de.exit.artnet2view.core.model.Transform3D(-6.25, hangHeight, 0.25, 0, 0, 0)));
        project.addTruss(new TrussElement(2L, de.exit.artnet2view.core.model.TrussType.STRAIGHT_3M, new de.exit.artnet2view.core.model.Transform3D(-4.50, hangHeight, 0.00, 0, 0, 0)));
        project.addTruss(new TrussElement(3L, de.exit.artnet2view.core.model.TrussType.STRAIGHT_3M, new de.exit.artnet2view.core.model.Transform3D(-1.50, hangHeight, 0.00, 0, 0, 0)));
        project.addTruss(new TrussElement(4L, de.exit.artnet2view.core.model.TrussType.STRAIGHT_3M, new de.exit.artnet2view.core.model.Transform3D(1.50, hangHeight, 0.00, 0, 0, 0)));
        project.addTruss(new TrussElement(5L, de.exit.artnet2view.core.model.TrussType.STRAIGHT_3M, new de.exit.artnet2view.core.model.Transform3D(4.50, hangHeight, 0.00, 0, 0, 0)));
        project.addTruss(new TrussElement(6L, de.exit.artnet2view.core.model.TrussType.CORNER_90, new de.exit.artnet2view.core.model.Transform3D(6.25, hangHeight, 0.25, 0, 90, 0)));

        // 2. Linker Seitenschenkel (4,50 m gesamt: 0.5m Ecke + 2x 2m)
        project.addTruss(new TrussElement(7L, de.exit.artnet2view.core.model.TrussType.STRAIGHT_2M, new de.exit.artnet2view.core.model.Transform3D(-6.50, hangHeight, 1.50, 0, 90, 0)));
        project.addTruss(new TrussElement(8L, de.exit.artnet2view.core.model.TrussType.STRAIGHT_2M, new de.exit.artnet2view.core.model.Transform3D(-6.50, hangHeight, 3.50, 0, 90, 0)));

        // 3. Rechter Seitenschenkel (4,50 m gesamt: 0.5m Ecke + 2x 2m)
        project.addTruss(new TrussElement(9L, de.exit.artnet2view.core.model.TrussType.STRAIGHT_2M, new de.exit.artnet2view.core.model.Transform3D(6.50, hangHeight, 1.50, 0, 90, 0)));
        project.addTruss(new TrussElement(10L, de.exit.artnet2view.core.model.TrussType.STRAIGHT_2M, new de.exit.artnet2view.core.model.Transform3D(6.50, hangHeight, 3.50, 0, 90, 0)));

        // 4. Bestückung: 24x LED PAR im 50cm-Raster an der Fronttraverse
        for (int i = 0; i < 24; i++) {
            long fixId = 100L + (i + 1);
            double xPos = -5.75 + (i * 0.50);
            int startCh = 1 + (i * 8);

            Fixture fix = new Fixture(
                    fixId,
                    String.format("Front Spot %02d", (i + 1)),
                    de.exit.artnet2view.core.model.FixtureType.LED_PAR,
                    0,          // Universe 0
                    startCh,    // DMX 1..185
                    8,          // 8 Kanäle (RGBW / Dimmer / Strobe)
                    new de.exit.artnet2view.core.model.Transform3D(xPos, hangHeight + 0.30, 0.00, 45.0, 0.0, 0.0), // Pitch 45° nach vorne geneigt
                    false,
                    false,
                    25.0
            );
            project.addFixture(fix);
        }

        return project;
    }
}
