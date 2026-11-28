package de.exit.artnet2view.core.fixture;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * A DMX channel operating mode of a fixture (e.g. "11-Channel Mode", "14CH").
 */
public class DmxMode {

    private final String name;
    private final List<ChannelDefinition> channels;

    public DmxMode(String name, List<ChannelDefinition> channels) {
        this.name = Objects.requireNonNull(name, "name must not be null");
        this.channels = Collections.unmodifiableList(new ArrayList<>(Objects.requireNonNull(channels, "channels must not be null")));
    }

    public String getName() {
        return name;
    }

    public int getChannelCount() {
        return channels.size();
    }

    public List<ChannelDefinition> getChannels() {
        return channels;
    }

    public boolean hasPanTilt() {
        return channels.stream().anyMatch(c -> c.type() == ChannelType.PAN || c.type() == ChannelType.TILT);
    }

    public int findChannelOffset(ChannelType type) {
        for (int i = 0; i < channels.size(); i++) {
            if (channels.get(i).type() == type) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public String toString() {
        return name + " (" + getChannelCount() + "CH)";
    }
}
