package de.exit.artnet2view.core.fixture;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Objects;

/**
 * Definition of a single DMX channel within a fixture mode.
 * <p>
 * Annotated with {@code @JsonCreator} for reliable Jackson deserialization,
 * including the {@code isFine} boolean which would otherwise be misdetected.
 * </p>
 *
 * @param index        1-based channel index within the mode (1, 2, ...)
 * @param name         Channel identifier (e.g. "Dimmer", "Pan", "Red")
 * @param type         Functional {@link ChannelType}
 * @param defaultValue Default value on power-on (0–255)
 * @param isFine       True if 16-bit fine-resolution channel
 */
public record ChannelDefinition(
        @JsonProperty("index") int index,
        @JsonProperty("name") String name,
        @JsonProperty("type") ChannelType type,
        @JsonProperty("defaultValue") int defaultValue,
        @JsonProperty("isFine") boolean isFine
) {
    @JsonCreator
    public ChannelDefinition {
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(type, "type must not be null");
        if (defaultValue < 0 || defaultValue > 255) {
            throw new IllegalArgumentException("defaultValue must be between 0 and 255: " + defaultValue);
        }
    }
}
