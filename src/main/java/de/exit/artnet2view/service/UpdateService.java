package de.exit.artnet2view.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.exit.artnet2view.Main;
import de.exit.artnet2view.core.model.UpdateChannel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * Automatischer Update-Dienst für artnet2view.
 * <p>
 * Prüft primär das Maven-Repository auf {@code maven.root1.de} für Releases und Snapshots
 * und nutzt die GitHub Releases API als nahtlosen Fallback.
 * Ermöglicht In-App-Updates auf Windows und Linux.
 * </p>
 */
public class UpdateService {

    private static final Logger log = LoggerFactory.getLogger(UpdateService.class);

    public static final String FALLBACK_VERSION = "0.11.0-SNAPSHOT";
    public static final String CURRENT_VERSION = resolveCurrentVersion();
    public static final String BUILD_TIMESTAMP = resolveBuildTimestamp();

    public static final String GITHUB_REPO = "exitishere42/artnet2view";
    public static final String API_URL = "https://api.github.com/repos/" + GITHUB_REPO + "/releases/latest";
    public static final String SNAPSHOT_TAG = "snapshot";
    public static final String SNAPSHOT_API_URL = "https://api.github.com/repos/" + GITHUB_REPO + "/releases/tags/" + SNAPSHOT_TAG;
    public static final String REPO_URL = "https://github.com/" + GITHUB_REPO;

    public static final String MAVEN_RELEASES_URL = "https://maven.root1.de/releases";
    public static final String MAVEN_SNAPSHOTS_URL = "https://maven.root1.de/snapshots";
    public static final String MAVEN_GROUP_ID = "de.exit";
    public static final String MAVEN_ARTIFACT_ID = "artnet2view";

    private static final DateTimeFormatter MAVEN_LAST_UPDATED_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss").withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter MAVEN_SNAPSHOT_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd.HHmmss").withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter STANDARD_DATE_TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter DISPLAY_DATE_TIME_FORMAT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm").withZone(ZoneId.systemDefault());

    /**
     * Parst verschiedene Datums- und Zeitstempelformate (ISO-8601, Maven lastUpdated, Maven snapshot timestamp)
     * in ein standardisiertes {@link Instant}.
     *
     * @param raw Roher Zeitstempel-String
     * @return {@link Instant} oder {@code null}, wenn der Zeitstempel ungültig oder leer ist
     */
    public static Instant parseTimestamp(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.matches("^\\d{14}$")) {
            try {
                return Instant.from(MAVEN_LAST_UPDATED_FORMAT.parse(trimmed));
            } catch (Exception ignored) {
            }
        }
        if (trimmed.matches("^\\d{8}\\.\\d{6}$")) {
            try {
                return Instant.from(MAVEN_SNAPSHOT_FORMAT.parse(trimmed));
            } catch (Exception ignored) {
            }
        }
        try {
            return Instant.parse(trimmed);
        } catch (Exception ignored) {
        }
        if (trimmed.contains(" ") && trimmed.length() >= 19) {
            try {
                return Instant.from(STANDARD_DATE_TIME_FORMAT.parse(trimmed.substring(0, 19)));
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    /**
     * Formatiert einen beliebigen Zeitstempel in ein lesbares Anzeigeformat ("dd.MM.yyyy, HH:mm").
     *
     * @param raw Roher Zeitstempel-String
     * @return Formatierter String oder leerer String bei ungültiger Eingabe
     */
    public static String formatDisplayTimestamp(String raw) {
        Instant instant = parseTimestamp(raw);
        if (instant == null) {
            return "";
        }
        try {
            return DISPLAY_DATE_TIME_FORMAT.format(instant);
        } catch (Exception e) {
            return "";
        }
    }

    public static boolean isSnapshot() {
        return CURRENT_VERSION != null && CURRENT_VERSION.toUpperCase().contains("SNAPSHOT");
    }

    private static String resolveBuildTimestamp() {
        try (InputStream is = UpdateService.class.getResourceAsStream("/de/exit/artnet2view/version.properties")) {
            if (is != null) {
                Properties props = new Properties();
                props.load(is);
                String ts = props.getProperty("build.timestamp");
                if (ts != null && !ts.isBlank() && !ts.startsWith("${")) {
                    return ts.trim();
                }
            }
        } catch (Exception ignored) {
        }
        return "";
    }

    private static String resolveCurrentVersion() {
        try (InputStream is = UpdateService.class.getResourceAsStream("/de/exit/artnet2view/version.properties")) {
            if (is != null) {
                Properties props = new Properties();
                props.load(is);
                String ver = props.getProperty("version");
                if (ver != null && !ver.isBlank() && !ver.startsWith("${")) {
                    return ver.trim();
                }
            }
        } catch (Exception ignored) {
        }

        Package pkg = UpdateService.class.getPackage();
        if (pkg != null && pkg.getImplementationVersion() != null && !pkg.getImplementationVersion().isBlank()) {
            return pkg.getImplementationVersion().trim();
        }

        return FALLBACK_VERSION;
    }

    public record ReleaseInfo(
            String tagName,
            String name,
            String body,
            String htmlUrl,
            boolean isNewer,
            String jarDownloadUrl,
            String jarFileName,
            long jarSize,
            String appImageDownloadUrl,
            String appImageFileName,
            long appImageSize,
            String publishedAt,
            UpdateChannel channel
    ) {
        public ReleaseInfo(String tagName, String name, String body, String htmlUrl, boolean isNewer,
                           String jarDownloadUrl, String jarFileName, long jarSize,
                           String appImageDownloadUrl, String appImageFileName, long appImageSize) {
            this(tagName, name, body, htmlUrl, isNewer, jarDownloadUrl, jarFileName, jarSize,
                    appImageDownloadUrl, appImageFileName, appImageSize, "", UpdateChannel.RELEASE);
        }
    }

    public static CompletableFuture<ReleaseInfo> checkLatestRelease() {
        return checkLatestRelease(isSnapshot() ? UpdateChannel.SNAPSHOT : UpdateChannel.RELEASE);
    }

    public static CompletableFuture<ReleaseInfo> checkLatestRelease(UpdateChannel channel) {
        final UpdateChannel targetChannel = channel != null ? channel : UpdateChannel.RELEASE;

        return CompletableFuture.supplyAsync(() -> {
            try {
                ReleaseInfo mavenInfo = checkMavenRepository(targetChannel);
                if (mavenInfo != null) {
                    log.info("Update-Informationen erfolgreich vom Maven-Repository ({}) bezogen: {}", targetChannel, mavenInfo.tagName());
                    return mavenInfo;
                }
            } catch (Exception e) {
                log.debug("Maven-Repository Update-Abfrage nicht erfolgreich ({}): {}", targetChannel, e.getMessage());
            }

            return checkGitHubRelease(targetChannel);
        });
    }

    public static ReleaseInfo checkMavenRepository(UpdateChannel targetChannel) {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(4))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();

        String groupPath = MAVEN_GROUP_ID.replace('.', '/');

        if (targetChannel == UpdateChannel.RELEASE) {
            String metadataUrl = MAVEN_RELEASES_URL + "/" + groupPath + "/" + MAVEN_ARTIFACT_ID + "/maven-metadata.xml";
            try {
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(metadataUrl))
                        .timeout(Duration.ofSeconds(6))
                        .header("User-Agent", "artnet2view-updater/" + CURRENT_VERSION)
                        .GET()
                        .build();

                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() == 200 && response.body() != null && !response.body().isBlank()) {
                    MavenMetadataParser.ReleaseMetadata meta = MavenMetadataParser.parseReleaseMetadata(response.body());
                    if (meta != null && meta.releaseVersion() != null && !meta.releaseVersion().isBlank()) {
                        String relVer = meta.releaseVersion();
                        boolean isNewer = isReleaseNewer(relVer, CURRENT_VERSION);
                        String jarUrl = MavenMetadataParser.buildReleaseJarUrl(MAVEN_RELEASES_URL, MAVEN_GROUP_ID, MAVEN_ARTIFACT_ID, relVer);
                        String jarName = MAVEN_ARTIFACT_ID + "-" + relVer + "-all.jar";
                        String changelogUrl = MavenMetadataParser.buildReleaseChangelogUrl(MAVEN_RELEASES_URL, MAVEN_GROUP_ID, MAVEN_ARTIFACT_ID, relVer);
                        String changelog = fetchChangelog(client, changelogUrl);
                        String body = !changelog.isBlank() ? changelog : "Offizielles Release über maven.root1.de";

                        return new ReleaseInfo(
                                relVer,
                                "artnet2view v" + relVer,
                                body,
                                MAVEN_RELEASES_URL,
                                isNewer,
                                jarUrl,
                                jarName,
                                0,
                                null,
                                null,
                                0,
                                meta.lastUpdated(),
                                UpdateChannel.RELEASE
                        );
                    }
                }
            } catch (Exception e) {
                log.debug("Konnte Release-Metadaten von maven.root1.de nicht laden: {}", e.getMessage());
            }
        } else {
            // SNAPSHOT-Kanal
            String currentBaseVersion = CURRENT_VERSION != null && CURRENT_VERSION.contains("-SNAPSHOT")
                    ? CURRENT_VERSION
                    : CURRENT_VERSION + "-SNAPSHOT";

            String targetSnapshotBaseVersion = currentBaseVersion;

            String artifactSnapshotMetaUrl = MAVEN_SNAPSHOTS_URL + "/" + groupPath + "/" + MAVEN_ARTIFACT_ID + "/maven-metadata.xml";
            try {
                HttpRequest artRequest = HttpRequest.newBuilder()
                        .uri(URI.create(artifactSnapshotMetaUrl))
                        .timeout(Duration.ofSeconds(6))
                        .header("User-Agent", "artnet2view-updater/" + CURRENT_VERSION)
                        .GET()
                        .build();

                HttpResponse<String> artResponse = client.send(artRequest, HttpResponse.BodyHandlers.ofString());
                if (artResponse.statusCode() == 200 && artResponse.body() != null && !artResponse.body().isBlank()) {
                    MavenMetadataParser.ReleaseMetadata artMeta = MavenMetadataParser.parseReleaseMetadata(artResponse.body());
                    if (artMeta != null && artMeta.versions() != null && !artMeta.versions().isEmpty()) {
                        if (artMeta.versions().size() == 1) {
                            targetSnapshotBaseVersion = artMeta.versions().get(0);
                        } else {
                            String newestVersion = artMeta.versions().get(artMeta.versions().size() - 1);
                            Instant newestInstant = Instant.MIN;
                            for (String v : artMeta.versions()) {
                                try {
                                    String vMetaUrl = MAVEN_SNAPSHOTS_URL + "/" + groupPath + "/" + MAVEN_ARTIFACT_ID + "/" + v + "/maven-metadata.xml";
                                    HttpRequest vReq = HttpRequest.newBuilder()
                                            .uri(URI.create(vMetaUrl))
                                            .timeout(Duration.ofSeconds(4))
                                            .header("User-Agent", "artnet2view-updater/" + CURRENT_VERSION)
                                            .GET()
                                            .build();
                                    HttpResponse<String> vRes = client.send(vReq, HttpResponse.BodyHandlers.ofString());
                                    if (vRes.statusCode() == 200 && vRes.body() != null) {
                                        MavenMetadataParser.SnapshotMetadata sm = MavenMetadataParser.parseSnapshotMetadata(vRes.body());
                                        if (sm != null && sm.lastUpdated() != null) {
                                            Instant ts = parseTimestamp(sm.lastUpdated());
                                            if (ts != null && ts.isAfter(newestInstant)) {
                                                newestInstant = ts;
                                                newestVersion = v;
                                            }
                                        }
                                    }
                                } catch (Exception ignored) {
                                }
                            }
                            targetSnapshotBaseVersion = newestVersion;
                        }
                    }
                }
            } catch (Exception e) {
                log.debug("Konnte Artefakt-Level Metadaten nicht laden: {}", e.getMessage());
            }

            String snapshotMetadataUrl = MAVEN_SNAPSHOTS_URL + "/" + groupPath + "/" + MAVEN_ARTIFACT_ID + "/" + targetSnapshotBaseVersion + "/maven-metadata.xml";
            try {
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(snapshotMetadataUrl))
                        .timeout(Duration.ofSeconds(6))
                        .header("User-Agent", "artnet2view-updater/" + CURRENT_VERSION)
                        .GET()
                        .build();

                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() == 200 && response.body() != null && !response.body().isBlank()) {
                    MavenMetadataParser.SnapshotMetadata meta = MavenMetadataParser.parseSnapshotMetadata(response.body());
                    if (meta != null && meta.allClassifierValue() != null && !meta.allClassifierValue().isBlank()) {
                        String snapVal = meta.allClassifierValue();
                        boolean isNewer = isSnapshotNewer(meta.lastUpdated(), BUILD_TIMESTAMP, meta.baseVersion(), CURRENT_VERSION);
                        String jarUrl = MavenMetadataParser.buildSnapshotJarUrl(MAVEN_SNAPSHOTS_URL, MAVEN_GROUP_ID, MAVEN_ARTIFACT_ID, meta.baseVersion(), snapVal);
                        String jarName = MAVEN_ARTIFACT_ID + "-" + snapVal + "-all.jar";

                        String changelogVal = (meta.changelogClassifierValue() != null && !meta.changelogClassifierValue().isBlank())
                                ? meta.changelogClassifierValue()
                                : snapVal;
                        String changelogUrl = MavenMetadataParser.buildSnapshotChangelogUrl(MAVEN_SNAPSHOTS_URL, MAVEN_GROUP_ID, MAVEN_ARTIFACT_ID, meta.baseVersion(), changelogVal);
                        String changelog = fetchChangelog(client, changelogUrl);
                        String body = !changelog.isBlank()
                                ? changelog
                                : "Entwicklungs-Snapshot über maven.root1.de (Build: " + meta.buildNumber() + ")";

                        return new ReleaseInfo(
                                meta.baseVersion(),
                                "artnet2view " + meta.baseVersion() + " (Snapshot)",
                                body,
                                MAVEN_SNAPSHOTS_URL,
                                isNewer,
                                jarUrl,
                                jarName,
                                0,
                                null,
                                null,
                                0,
                                meta.lastUpdated(),
                                UpdateChannel.SNAPSHOT
                        );
                    }
                }
            } catch (Exception e) {
                log.debug("Konnte Snapshot-Metadaten von maven.root1.de nicht laden: {}", e.getMessage());
            }
        }
        return null;
    }

    public static String fetchChangelog(HttpClient client, String changelogUrl) {
        if (client == null || changelogUrl == null || changelogUrl.isBlank()) {
            return "";
        }
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(changelogUrl))
                    .timeout(Duration.ofSeconds(4))
                    .header("User-Agent", "artnet2view-updater/" + CURRENT_VERSION)
                    .GET()
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 200 && response.body() != null && !response.body().isBlank()) {
                return response.body().trim();
            }
        } catch (Exception e) {
            log.debug("Konnte Remote-Changelog nicht laden: {}", e.getMessage());
        }
        return "";
    }

    public static ReleaseInfo checkGitHubRelease(UpdateChannel targetChannel) {
        final String endpoint = targetChannel == UpdateChannel.SNAPSHOT ? SNAPSHOT_API_URL : API_URL;
        try {
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(6))
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .build();

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(10))
                    .header("User-Agent", "artnet2view-updater/" + CURRENT_VERSION)
                    .header("Accept", "application/vnd.github.v3+json")
                    .GET()
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IllegalStateException("GitHub API Fehler (" + targetChannel + "): HTTP " + response.statusCode());
            }

            return parseReleaseJson(response.body(), CURRENT_VERSION, targetChannel);
        } catch (Exception e) {
            log.warn("Konnte GitHub Releases für Kanal {} nicht abrufen: {}", targetChannel, e.getMessage());
            throw new RuntimeException(e);
        }
    }

    public static ReleaseInfo parseReleaseJson(String json, String currentVersion) throws Exception {
        return parseReleaseJson(json, currentVersion, UpdateChannel.RELEASE);
    }

    public static ReleaseInfo parseReleaseJson(String json, String currentVersion, UpdateChannel targetChannel) throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        JsonNode root = mapper.readTree(json);

        String tagName = root.path("tag_name").asText("");
        String name = root.path("name").asText(tagName);
        String body = root.path("body").asText("");
        String htmlUrl = root.path("html_url").asText(REPO_URL);
        String publishedAt = root.path("published_at").asText("");

        String jarUrl = null;
        String jarName = null;
        long jarSize = 0;

        String appImageUrl = null;
        String appImageName = null;
        long appImageSize = 0;

        JsonNode assets = root.path("assets");
        if (assets.isArray()) {
            for (JsonNode asset : assets) {
                String aName = asset.path("name").asText("");
                String aUrl = asset.path("browser_download_url").asText("");
                long aSize = asset.path("size").asLong(0);

                if (aName.endsWith("-all.jar") || (aName.endsWith(".jar") && !aName.contains("javadoc") && !aName.contains("sources"))) {
                    jarUrl = aUrl;
                    jarName = aName;
                    jarSize = aSize;
                } else if (aName.endsWith(".AppImage")) {
                    appImageUrl = aUrl;
                    appImageName = aName;
                    appImageSize = aSize;
                }
            }
        }

        boolean isNewer;
        if (targetChannel == UpdateChannel.SNAPSHOT) {
            isNewer = isSnapshotNewer(publishedAt, BUILD_TIMESTAMP, currentVersion);
        } else {
            isNewer = isReleaseNewer(tagName, currentVersion);
        }

        return new ReleaseInfo(
                tagName,
                name,
                body,
                htmlUrl,
                isNewer,
                jarUrl,
                jarName,
                jarSize,
                appImageUrl,
                appImageName,
                appImageSize,
                publishedAt,
                targetChannel
        );
    }

    public static boolean isSnapshotNewer(String publishedAt, String localTimestamp, String currentVersion) {
        return isSnapshotNewer(publishedAt, localTimestamp, null, currentVersion);
    }

    public static boolean isSnapshotNewer(String publishedAt, String localTimestamp, String remoteVersion, String currentVersion) {
        if (currentVersion != null && !currentVersion.toUpperCase().contains("SNAPSHOT")) {
            return true;
        }

        if (remoteVersion != null && isVersionNewer(remoteVersion, currentVersion)) {
            return true;
        }

        Instant remoteTime = parseTimestamp(publishedAt);
        Instant localTime = parseTimestamp(localTimestamp);

        if (remoteTime != null && localTime != null) {
            long secondsDiff = Duration.between(localTime, remoteTime).toSeconds();
            return secondsDiff > 60;
        }

        return false;
    }

    public static boolean isReleaseNewer(String latestTag, String currentVersion) {
        if (latestTag == null || latestTag.isBlank()) {
            return false;
        }
        if (currentVersion != null && currentVersion.toUpperCase().contains("SNAPSHOT")) {
            return true;
        }
        return isVersionNewer(latestTag, currentVersion);
    }

    public static boolean isVersionNewer(String latestTag, String currentVersion) {
        if (latestTag == null || currentVersion == null) {
            return false;
        }
        String cleanLatest = latestTag.trim().replaceAll("^[^0-9]+", "");
        String cleanCurrent = currentVersion.trim().replaceAll("^[^0-9]+", "");
        if (cleanLatest.isEmpty() || cleanCurrent.isEmpty()) {
            return false;
        }

        String[] latParts = cleanLatest.split("[.\\-_]");
        String[] curParts = cleanCurrent.split("[.\\-_]");
        int len = Math.max(latParts.length, curParts.length);
        for (int i = 0; i < len; i++) {
            int l = i < latParts.length ? parsePart(latParts[i]) : 0;
            int c = i < curParts.length ? parsePart(curParts[i]) : 0;
            if (l > c) {
                return true;
            }
            if (l < c) {
                return false;
            }
        }
        return false;
    }

    private static int parsePart(String s) {
        try {
            String digits = s.replaceAll("[^0-9].*$", "");
            return digits.isEmpty() ? 0 : Integer.parseInt(digits);
        } catch (Exception e) {
            return 0;
        }
    }

    public static void openWebpage(String url) {
        if (url == null || url.isBlank()) {
            return;
        }
        try {
            if (java.awt.Desktop.isDesktopSupported() && java.awt.Desktop.getDesktop().isSupported(java.awt.Desktop.Action.BROWSE)) {
                java.awt.Desktop.getDesktop().browse(new URI(url));
            } else {
                new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", url).start();
            }
        } catch (Exception e) {
            log.warn("Could not open webpage: {}", url, e);
        }
    }

    public static CompletableFuture<Void> performUpdate(
            ReleaseInfo release,
            Consumer<Double> progressCallback,
            Consumer<String> statusCallback
    ) {
        return CompletableFuture.runAsync(() -> {
            try {
                File codeSource;
                try {
                    codeSource = new File(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI());
                } catch (Exception e) {
                    codeSource = new File(".");
                }

                File installDir = codeSource.isDirectory() ? codeSource : codeSource.getParentFile();
                if (installDir == null) {
                    installDir = new File(".");
                }

                String appImagePath = System.getenv("APPIMAGE");
                boolean isAppImage = appImagePath != null && new File(appImagePath).exists() && release.appImageDownloadUrl() != null;
                boolean isWindows = System.getProperty("os.name").toLowerCase().contains("win");

                if (isAppImage) {
                    statusCallback.accept("Lade neues AppImage herunter...");
                    File targetAppImage = new File(appImagePath);
                    File tempFile = new File(targetAppImage.getParentFile(), targetAppImage.getName() + ".download");

                    downloadFile(release.appImageDownloadUrl(), tempFile, release.appImageSize(), progressCallback, statusCallback);

                    tempFile.setExecutable(true, false);
                    statusCallback.accept("Ersetze AppImage...");
                    Files.move(tempFile.toPath(), targetAppImage.toPath(), StandardCopyOption.REPLACE_EXISTING);

                    statusCallback.accept("Starte neue Version...");
                    new ProcessBuilder(targetAppImage.getAbsolutePath()).start();
                    System.exit(0);
                    return;
                }

                if (release.jarDownloadUrl() == null) {
                    throw new IllegalStateException("Kein passendes Release-JAR in den Assets gefunden.");
                }

                statusCallback.accept("Lade Programmdatei herunter...");
                File tempJar = new File(installDir, "artnet2view-update.jar");
                downloadFile(release.jarDownloadUrl(), tempJar, release.jarSize(), progressCallback, statusCallback);

                String newJarName = release.jarFileName() != null ? release.jarFileName() : "artnet2view-" + release.tagName() + "-all.jar";
                File targetJar = new File(installDir, newJarName);

                if (!isWindows) {
                    statusCallback.accept("Wende Update an...");
                    Files.move(tempJar.toPath(), targetJar.toPath(), StandardCopyOption.REPLACE_EXISTING);

                    File runSh = new File(installDir, "run.sh");
                    if (runSh.exists()) {
                        String runScriptContent = "#!/usr/bin/env bash\n" +
                                "SCRIPT_DIR=\"$(cd \"$(dirname \"${BASH_SOURCE[0]}\")\" && pwd)\"\n" +
                                "cd \"$SCRIPT_DIR\"\n" +
                                "exec java -jar \"$SCRIPT_DIR/" + targetJar.getName() + "\" \"$@\"\n";
                        Files.writeString(runSh.toPath(), runScriptContent);
                        runSh.setExecutable(true);
                        statusCallback.accept("Starte artnet2view neu...");
                        new ProcessBuilder("bash", runSh.getAbsolutePath()).directory(installDir).start();
                    } else {
                        statusCallback.accept("Starte artnet2view neu...");
                        new ProcessBuilder("java", "-jar", targetJar.getAbsolutePath()).directory(installDir).start();
                    }
                    System.exit(0);
                } else {
                    statusCallback.accept("Bereite Neustart vor...");
                    String runningJar = (codeSource != null && codeSource.isFile()) ? codeSource.getName() : "artnet2view-*.jar";
                    File updateBat = new File(installDir, "update-runner.bat");
                    String batContent = "@echo off\r\n" +
                            "chcp 65001 >nul 2>&1\r\n" +
                            "timeout /t 1 /nobreak >nul\r\n" +
                            ":wait\r\n" +
                            "del \"%~dp0artnet2view-*-all.jar\" >nul 2>&1\r\n" +
                            "if exist \"%~dp0" + runningJar + "\" (\r\n" +
                            "    timeout /t 1 /nobreak >nul\r\n" +
                            "    goto wait\r\n" +
                            ")\r\n" +
                            "move /y \"%~dp0artnet2view-update.jar\" \"%~dp0" + targetJar.getName() + "\" >nul 2>&1\r\n" +
                            "if exist \"%~dp0run.bat\" (\r\n" +
                            "    start \"\" \"%~dp0run.bat\"\r\n" +
                            ") else (\r\n" +
                            "    start \"\" javaw -jar \"%~dp0" + targetJar.getName() + "\"\r\n" +
                            ")\r\n" +
                            "del \"%~f0\"\r\n";

                    Files.writeString(updateBat.toPath(), batContent);
                    statusCallback.accept("Starte artnet2view neu...");
                    new ProcessBuilder("cmd.exe", "/c", "start", "/b", updateBat.getAbsolutePath())
                            .directory(installDir)
                            .start();
                    System.exit(0);
                }
            } catch (Exception e) {
                log.error("Failed to execute update: {}", e.getMessage(), e);
                throw new RuntimeException(e);
            }
        });
    }

    private static void downloadFile(
            String downloadUrl,
            File destination,
            long expectedSize,
            Consumer<Double> progressCallback,
            Consumer<String> statusCallback
    ) throws Exception {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.ALWAYS)
                .build();

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(downloadUrl))
                .header("User-Agent", "artnet2view-updater/" + CURRENT_VERSION)
                .GET()
                .build();

        HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode() != 200) {
            throw new IllegalStateException("Download fehlgeschlagen: HTTP " + response.statusCode());
        }

        long totalBytes = expectedSize;
        if (totalBytes <= 0) {
            totalBytes = response.headers().firstValueAsLong("Content-Length").orElse(0);
        }

        try (InputStream in = response.body();
             FileOutputStream out = new FileOutputStream(destination)) {
            byte[] buffer = new byte[8192];
            long bytesReadTotal = 0;
            int bytesRead;

            long lastProgressUpdate = 0;
            while ((bytesRead = in.read(buffer)) != -1) {
                out.write(buffer, 0, bytesRead);
                bytesReadTotal += bytesRead;

                long now = System.currentTimeMillis();
                if (now - lastProgressUpdate > 100 || bytesReadTotal == totalBytes) {
                    lastProgressUpdate = now;
                    if (totalBytes > 0) {
                        double progress = (double) bytesReadTotal / totalBytes;
                        progressCallback.accept(progress);
                        long currentMb = bytesReadTotal / (1024 * 1024);
                        long totalMb = totalBytes / (1024 * 1024);
                        statusCallback.accept(String.format("Lade herunter: %d MB / %d MB (%.0f%%)", currentMb, totalMb, progress * 100));
                    } else {
                        statusCallback.accept(String.format("Lade herunter: %d MB", bytesReadTotal / (1024 * 1024)));
                    }
                }
            }
        }
    }
}
