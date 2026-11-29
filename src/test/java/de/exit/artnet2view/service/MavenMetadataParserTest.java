package de.exit.artnet2view.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit-Tests für den Maven-Metadaten-Parser in artnet2view.
 */
class MavenMetadataParserTest {

    private static final String RELEASE_XML = """
            <?xml version="1.0" encoding="UTF-8"?>
            <metadata>
              <groupId>de.exit</groupId>
              <artifactId>artnet2view</artifactId>
              <versioning>
                <release>0.10.0</release>
                <latest>0.10.0</latest>
                <versions>
                  <version>0.9.0</version>
                  <version>0.10.0</version>
                </versions>
                <lastUpdated>20261129140000</lastUpdated>
              </versioning>
            </metadata>
            """;

    private static final String SNAPSHOT_XML = """
            <?xml version="1.0" encoding="UTF-8"?>
            <metadata modelVersion="1.1.0">
              <groupId>de.exit</groupId>
              <artifactId>artnet2view</artifactId>
              <version>0.11.0-SNAPSHOT</version>
              <versioning>
                <snapshot>
                  <timestamp>20261129.150000</timestamp>
                  <buildNumber>1</buildNumber>
                </snapshot>
                <lastUpdated>20261129150000</lastUpdated>
                <snapshotVersions>
                  <snapshotVersion>
                    <classifier>all</classifier>
                    <extension>jar</extension>
                    <value>0.11.0-20261129.150000-1</value>
                    <updated>20261129150000</updated>
                  </snapshotVersion>
                  <snapshotVersion>
                    <classifier>changelog</classifier>
                    <extension>md</extension>
                    <value>0.11.0-20261129.150000-1</value>
                    <updated>20261129150000</updated>
                  </snapshotVersion>
                </snapshotVersions>
              </versioning>
            </metadata>
            """;

    @Test
    @DisplayName("Should parse release metadata accurately")
    void testParseReleaseMetadata() {
        MavenMetadataParser.ReleaseMetadata meta = MavenMetadataParser.parseReleaseMetadata(RELEASE_XML);
        assertThat(meta).isNotNull();
        assertThat(meta.groupId()).isEqualTo("de.exit");
        assertThat(meta.artifactId()).isEqualTo("artnet2view");
        assertThat(meta.releaseVersion()).isEqualTo("0.10.0");
        assertThat(meta.versions()).containsExactly("0.9.0", "0.10.0");
        assertThat(meta.lastUpdated()).isEqualTo("20261129140000");
    }

    @Test
    @DisplayName("Should parse snapshot metadata accurately")
    void testParseSnapshotMetadata() {
        MavenMetadataParser.SnapshotMetadata meta = MavenMetadataParser.parseSnapshotMetadata(SNAPSHOT_XML);
        assertThat(meta).isNotNull();
        assertThat(meta.groupId()).isEqualTo("de.exit");
        assertThat(meta.artifactId()).isEqualTo("artnet2view");
        assertThat(meta.baseVersion()).isEqualTo("0.11.0-SNAPSHOT");
        assertThat(meta.timestamp()).isEqualTo("20261129.150000");
        assertThat(meta.buildNumber()).isEqualTo(1);
        assertThat(meta.allClassifierValue()).isEqualTo("0.11.0-20261129.150000-1");
        assertThat(meta.changelogClassifierValue()).isEqualTo("0.11.0-20261129.150000-1");
    }
}
