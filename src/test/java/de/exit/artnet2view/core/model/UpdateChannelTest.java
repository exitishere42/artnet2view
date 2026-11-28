package de.exit.artnet2view.core.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link UpdateChannel}.
 */
class UpdateChannelTest {

    @Test
    @DisplayName("Should detect default channel from version string")
    void testDefaultForVersion() {
        assertThat(UpdateChannel.defaultForVersion("0.6.0-SNAPSHOT")).isEqualTo(UpdateChannel.SNAPSHOT);
        assertThat(UpdateChannel.defaultForVersion("1.0.0-snapshot")).isEqualTo(UpdateChannel.SNAPSHOT);
        assertThat(UpdateChannel.defaultForVersion("0.5.2")).isEqualTo(UpdateChannel.RELEASE);
        assertThat(UpdateChannel.defaultForVersion(null)).isEqualTo(UpdateChannel.RELEASE);
    }
}
