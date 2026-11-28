package de.exit.artnet2view.core.fixture;

import de.exit.artnet2view.core.model.FixtureType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Fixture definition with manufacturer, model, and supported DMX operating modes.
 */
public class FixtureDefinition {

    private final String id;
    private final String manufacturer;
    private final String model;
    private final FixtureType fixtureType;
    private final List<DmxMode> modes;

    public FixtureDefinition(String id, String manufacturer, String model, FixtureType fixtureType, List<DmxMode> modes) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.manufacturer = Objects.requireNonNull(manufacturer, "manufacturer must not be null");
        this.model = Objects.requireNonNull(model, "model must not be null");
        this.fixtureType = fixtureType != null ? fixtureType : FixtureType.MOVING_HEAD_SPOT;
        if (modes == null || modes.isEmpty()) {
            throw new IllegalArgumentException("modes must not be null or empty");
        }
        this.modes = Collections.unmodifiableList(new ArrayList<>(modes));
    }

    public String getId() {
        return id;
    }

    public String getManufacturer() {
        return manufacturer;
    }

    public String getModel() {
        return model;
    }

    public FixtureType getFixtureType() {
        return fixtureType;
    }

    public List<DmxMode> getModes() {
        return modes;
    }

    public DmxMode getDefaultMode() {
        return modes.getFirst();
    }

    public String getFullName() {
        return manufacturer + " - " + model;
    }

    public boolean isMovingHead() {
        return fixtureType.isMovingHead() || modes.stream().anyMatch(DmxMode::hasPanTilt);
    }

    @Override
    public String toString() {
        return getFullName();
    }
}
