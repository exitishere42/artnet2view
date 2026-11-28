package de.exit.artnet2view.service;

import de.exit.artnet2view.core.model.UpdateChannel;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for SemVer comparison, snapshot resolution, and GitHub API release JSON parsing in UpdateService.
 */
class UpdateServiceTest {

    @Test
    @DisplayName("Should compare SemVer release tags accurately")
    void testIsVersionNewer() {
        assertThat(UpdateService.isVersionNewer("v1.2.0", "1.1.0")).isTrue();
        assertThat(UpdateService.isVersionNewer("v0.7.0", "0.6.0")).isTrue();
        assertThat(UpdateService.isVersionNewer("v1.1.1", "1.1.0")).isTrue();
        assertThat(UpdateService.isVersionNewer("v2.0.0", "1.1.0")).isTrue();

        assertThat(UpdateService.isVersionNewer("v0.6.0", "0.6.0")).isFalse();
        assertThat(UpdateService.isVersionNewer("v0.5.2", "0.6.0")).isFalse();
        assertThat(UpdateService.isVersionNewer("v0.5.1", "0.6.0-SNAPSHOT")).isFalse();
        assertThat(UpdateService.isVersionNewer("v0.5.0", "0.6.0-SNAPSHOT")).isFalse();
        assertThat(UpdateService.isVersionNewer("v1.1.0", "1.1.0")).isFalse();
        assertThat(UpdateService.isVersionNewer("1.1.0", "1.1.0")).isFalse();
        assertThat(UpdateService.isVersionNewer("v1.0.9", "1.1.0")).isFalse();
        assertThat(UpdateService.isVersionNewer(null, "1.1.0")).isFalse();
    }

    @Test
    @DisplayName("Should detect snapshot builds and compare timestamps")
    void testSnapshotTimestampComparison() {
        String olderTimestamp = "2026-11-28T10:00:00Z";
        String newerTimestamp = "2026-11-28T14:00:00Z";

        assertThat(UpdateService.isSnapshotNewer(newerTimestamp, olderTimestamp, "0.6.0-SNAPSHOT")).isTrue();
        assertThat(UpdateService.isSnapshotNewer(olderTimestamp, newerTimestamp, "0.6.0-SNAPSHOT")).isFalse();

        // Release installations can always switch to snapshot
        assertThat(UpdateService.isSnapshotNewer(olderTimestamp, newerTimestamp, "0.5.2")).isTrue();
    }

    @Test
    @DisplayName("Should correctly detect if a stable release is newer than current version (also for Snapshots)")
    void testReleaseNewerFromSnapshot() {
        // Snapshot-Version, gleiches Release-Tag → KEIN Update (Fix für falschen Update-Alert)
        assertThat(UpdateService.isReleaseNewer("v0.7.0", "0.7.0-SNAPSHOT")).isFalse();
        assertThat(UpdateService.isReleaseNewer("0.7.0", "0.7.0-SNAPSHOT")).isFalse();

        // Snapshot-Version, neuere Release-Version → Update verfügbar
        assertThat(UpdateService.isReleaseNewer("v0.8.0", "0.7.0-SNAPSHOT")).isTrue();
        assertThat(UpdateService.isReleaseNewer("v1.0.0", "0.7.0-SNAPSHOT")).isTrue();

        // Snapshot-Version, ältere Release-Version → kein Update
        assertThat(UpdateService.isReleaseNewer("v0.5.2", "0.6.0-SNAPSHOT")).isFalse();

        // Stabiles Release vs stabiles Release
        assertThat(UpdateService.isReleaseNewer("v0.5.0", "0.5.2")).isFalse();
        assertThat(UpdateService.isReleaseNewer("v0.6.0", "0.5.2")).isTrue();

        // Null-Safety
        assertThat(UpdateService.isReleaseNewer(null, "0.7.0-SNAPSHOT")).isFalse();
        assertThat(UpdateService.isReleaseNewer("v0.7.0", null)).isFalse();
    }

    @Test
    @DisplayName("Should parse GitHub Release JSON response cleanly for Release and Snapshot channels")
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

        UpdateService.ReleaseInfo info = UpdateService.parseReleaseJson(sampleJson, "1.1.0", UpdateChannel.RELEASE);
        assertThat(info.tagName()).isEqualTo("v1.2.0");
        assertThat(info.isNewer()).isTrue();
        assertThat(info.channel()).isEqualTo(UpdateChannel.RELEASE);
        assertThat(info.jarFileName()).isEqualTo("artnet2view-1.2.0-all.jar");
        assertThat(info.appImageFileName()).isEqualTo("artnet2view-x86_64.AppImage");
        assertThat(info.body()).contains("3D Gizmo");
    }
}
