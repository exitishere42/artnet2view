package de.exit.artnet2view.service;

import de.exit.artnet2view.core.fixture.FixtureDefinition;
import de.exit.artnet2view.core.fixture.parser.FixtureParser;
import de.exit.artnet2view.core.fixture.parser.GdtfParser;
import de.exit.artnet2view.core.fixture.parser.QxfParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

/**
 * Service managing all available fixture definitions (Fixture Library).
 * Loads built-in standard profiles and allows dynamic importing of QLC+ (.qxf) and GDTF (.gdtf) files.
 */
public class FixtureLibraryService {

    private static final Logger log = LoggerFactory.getLogger(FixtureLibraryService.class);

    private static final String[] BUILTIN_FIXTURES = {
            "/fixtures/generic-dimmer.qxf",
            "/fixtures/generic-rgb-par.qxf",
            "/fixtures/generic-rgbw-par.qxf",
            "/fixtures/generic-moving-head.qxf",
            "/fixtures/uking-zq02040.qxf"
    };

    private final List<FixtureDefinition> definitions = new CopyOnWriteArrayList<>();
    private final List<FixtureParser> parsers = new ArrayList<>();

    public FixtureLibraryService() {
        parsers.add(new QxfParser());
        parsers.add(new GdtfParser());

        loadBuiltinFixtures();
        loadUserFixtures();
    }

    private void loadUserFixtures() {
        List<File> searchDirs = new ArrayList<>();
        String userHome = System.getProperty("user.home");
        if (userHome != null) {
            searchDirs.add(new File(userHome, "Documents/QLC+ Saves/qxf"));
            searchDirs.add(new File(userHome, "QLC+ Saves/qxf"));
            searchDirs.add(new File(userHome, ".qlcplus/fixtures"));
        }

        for (File dir : searchDirs) {
            if (dir.exists() && dir.isDirectory()) {
                File[] files = dir.listFiles((d, name) -> {
                    String lower = name.toLowerCase(Locale.ROOT);
                    return lower.endsWith(".qxf") || lower.endsWith(".gdtf");
                });
                if (files != null) {
                    for (File file : files) {
                        try {
                            importFixture(file);
                        } catch (Exception ex) {
                            log.debug("Failed to load user fixture from {}", file.getAbsolutePath(), ex);
                        }
                    }
                }
            }
        }
    }

    private void loadBuiltinFixtures() {
        for (String resourcePath : BUILTIN_FIXTURES) {
            try (InputStream in = getClass().getResourceAsStream(resourcePath)) {
                if (in != null) {
                    String fileName = resourcePath.substring(resourcePath.lastIndexOf('/') + 1);
                    importFixture(in, fileName);
                } else {
                    log.warn("Built-in fixture resource not found: {}", resourcePath);
                }
            } catch (Exception ex) {
                log.warn("Failed to load built-in fixture: {}", resourcePath, ex);
            }
        }
    }

    public FixtureDefinition importFixture(File file) throws Exception {
        Objects.requireNonNull(file, "file must not be null");
        try (InputStream in = new FileInputStream(file)) {
            return importFixture(in, file.getName());
        }
    }

    public FixtureDefinition importFixture(InputStream in, String fileName) throws Exception {
        Objects.requireNonNull(in, "in must not be null");
        Objects.requireNonNull(fileName, "fileName must not be null");

        FixtureParser matchedParser = null;
        for (FixtureParser parser : parsers) {
            if (parser.supports(fileName)) {
                matchedParser = parser;
                break;
            }
        }

        if (matchedParser == null) {
            throw new IllegalArgumentException("Unsupported fixture format: " + fileName + ". Expected .qxf or .gdtf");
        }

        FixtureDefinition def = matchedParser.parse(in, fileName);
        addDefinition(def);
        return def;
    }

    public void addDefinition(FixtureDefinition def) {
        Objects.requireNonNull(def, "def must not be null");
        definitions.removeIf(d -> d.getId().equalsIgnoreCase(def.getId()));
        definitions.add(def);
        log.info("Registered fixture definition: {} ({}) with {} mode(s)", def.getFullName(), def.getId(), def.getModes().size());
    }

    public List<FixtureDefinition> getDefinitions() {
        return Collections.unmodifiableList(definitions);
    }

    public List<String> getManufacturers() {
        return definitions.stream()
                .map(FixtureDefinition::getManufacturer)
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .collect(Collectors.toList());
    }

    public List<FixtureDefinition> getByManufacturer(String manufacturer) {
        if (manufacturer == null || manufacturer.isBlank()) {
            return Collections.emptyList();
        }
        return definitions.stream()
                .filter(d -> d.getManufacturer().equalsIgnoreCase(manufacturer.trim()))
                .sorted(Comparator.comparing(FixtureDefinition::getModel, String.CASE_INSENSITIVE_ORDER))
                .collect(Collectors.toList());
    }

    public List<FixtureDefinition> search(String query) {
        if (query == null || query.isBlank()) {
            return new ArrayList<>(definitions);
        }
        String q = query.toLowerCase(Locale.ROOT).trim();
        return definitions.stream()
                .filter(d -> d.getFullName().toLowerCase(Locale.ROOT).contains(q)
                        || d.getManufacturer().toLowerCase(Locale.ROOT).contains(q)
                        || d.getModel().toLowerCase(Locale.ROOT).contains(q))
                .sorted(Comparator.comparing(FixtureDefinition::getFullName, String.CASE_INSENSITIVE_ORDER))
                .collect(Collectors.toList());
    }

    public Optional<FixtureDefinition> findById(String id) {
        if (id == null) return Optional.empty();
        return definitions.stream().filter(d -> d.getId().equalsIgnoreCase(id)).findFirst();
    }
}
