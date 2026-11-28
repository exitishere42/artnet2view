package de.exit.artnet2view.core.fixture;

import java.util.Objects;

/**
 * Definition of a single DMX channel within a fixture mode.
 *
 * @param index        1-based channel index within the mode (1, 2, ...)
 * @param name         Channel identifier (e.g. "Dimmer", "Pan", "Red")
 * @param type         Functional {@link ChannelType}
 * @param defaultValue Default value on power-on (0–255)
 * @param isFine       True if 16-bit fine-resolution channel
 */
public record ChannelDefinition(
        int index,
        String name,
        ChannelType type,
        int defaultValue,
        boolean isFine
) {
    public ChannelDefinition {
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(type, "type must not be null");
        if (defaultValue < 0 || defaultValue > 255) {
            throw new IllegalArgumentException("defaultValue must be between 0 and 255: " + defaultValue);
        }
    }
}
