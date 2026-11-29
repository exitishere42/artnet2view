package de.exit.artnet2view.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for SemVer comparison and GitHub API release JSON parsing in UpdateService.
 */
class UpdateServiceTest {

    @Test
    @DisplayName("Should compare SemVer release tags accurately")
    void testIsVersionNewer() {
        assertThat(UpdateService.isVersionNewer("v1.2.0", "1.1.0")).isTrue();
        assertThat(UpdateService.isVersionNewer("v0.9.0", "0.8.0")).isTrue();
        assertThat(UpdateService.isVersionNewer("v1.1.1", "1.1.0")).isTrue();
        assertThat(UpdateService.isVersionNewer("v2.0.0", "1.1.0")).isTrue();

        assertThat(UpdateService.isVersionNewer("v0.8.0", "0.8.0")).isFalse();
        assertThat(UpdateService.isVersionNewer("v0.7.2", "0.8.0")).isFalse();
        assertThat(UpdateService.isVersionNewer("v1.1.0", "1.1.0")).isFalse();
        assertThat(UpdateService.isVersionNewer("1.1.0", "1.1.0")).isFalse();
        assertThat(UpdateService.isVersionNewer("v1.0.9", "1.1.0")).isFalse();
        assertThat(UpdateService.isVersionNewer(null, "1.1.0")).isFalse();
    }

    @Test
    @DisplayName("Should correctly detect if a release is newer than current version")
    void testIsReleaseNewer() {
        assertThat(UpdateService.isReleaseNewer("v0.9.0", "0.8.0")).isTrue();
        assertThat(UpdateService.isReleaseNewer("v1.0.0", "0.8.0")).isTrue();
        assertThat(UpdateService.isReleaseNewer("v0.8.0", "0.8.0")).isFalse();
        assertThat(UpdateService.isReleaseNewer("v0.7.0", "0.8.0")).isFalse();

        // Null-Safety
        assertThat(UpdateService.isReleaseNewer(null, "0.8.0")).isFalse();
        assertThat(UpdateService.isReleaseNewer("v0.9.0", null)).isFalse();
    }

    @Test
    @DisplayName("Should parse GitHub Release JSON response cleanly")
    void testParseReleaseJson() throws Exception {
        String sampleJson = """
                {
                  "tag_name": "v1.2.0",
                  "name": "artnet2view v1.2.0",
                  "body": "## Features\\n- 3D Gizmo\\n- ZQ02040",
                  "published_at": "2026-11-28T12:00:00Z",
                  "html_url": "https://github.com/exitishere42/artnet2view/releases/tag/v1.2.0",
                  "assets": [
                    {
                      "name": "artnet2view-1.2.0-all.jar",
                      "browser_download_url": "https://github.com/exitishere42/artnet2view/releases/download/v1.2.0/artnet2view-1.2.0-all.jar",
                      "size": 18271116
                    },
                    {
                      "name": "artnet2view-x86_64.AppImage",
                      "browser_download_url": "https://github.com/exitishere42/artnet2view/releases/download/v1.2.0/artnet2view-x86_64.AppImage",
                      "size": 16645120
                    }
                  ]
                }
                """;

        UpdateService.ReleaseInfo info = UpdateService.parseReleaseJson(sampleJson, "1.1.0");
        assertThat(info.tagName()).isEqualTo("v1.2.0");
        assertThat(info.isNewer()).isTrue();
        assertThat(info.jarFileName()).isEqualTo("artnet2view-1.2.0-all.jar");
        assertThat(info.appImageFileName()).isEqualTo("artnet2view-x86_64.AppImage");
        assertThat(info.body()).contains("3D Gizmo");
    }

    @Test
    @DisplayName("Should parse and format timestamps from various sources")
    void testTimestamps() {
        java.time.Instant iso = UpdateService.parseTimestamp("2026-11-29T15:00:00Z");
        assertThat(iso).isNotNull();

        java.time.Instant mavenCompact = UpdateService.parseTimestamp("20261129150000");
        assertThat(mavenCompact).isEqualTo(iso);

        java.time.Instant mavenSnapshot = UpdateService.parseTimestamp("20261129.150000");
        assertThat(mavenSnapshot).isEqualTo(iso);

        assertThat(UpdateService.parseTimestamp(null)).isNull();
        assertThat(UpdateService.parseTimestamp("")).isNull();

        String formatted = UpdateService.formatDisplayTimestamp("20261129150000");
        assertThat(formatted).matches("^\\d{2}\\.\\d{2}\\.\\d{4}, \\d{2}:\\d{2}$");
    }

    @Test
    @DisplayName("Should detect newer snapshots based on build timestamps")
    void testSnapshotUpdates() {
        String older = "20261129140000";
        String newer = "20261129143000";

        assertThat(UpdateService.isSnapshotNewer(newer, older, "0.11.0-SNAPSHOT")).isTrue();
        assertThat(UpdateService.isSnapshotNewer(older, newer, "0.11.0-SNAPSHOT")).isFalse();

        // Release to Snapshot switch
        assertThat(UpdateService.isSnapshotNewer(older, newer, "0.10.0")).isTrue();
    }
}
