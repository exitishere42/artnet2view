package de.exit.artnet2view.core.model;

/**
 * Update-Kanal für die Software-Aktualisierung von artnet2view.
 * <p>
 * Erlaubt das Umschalten zwischen stabilen Meilenstein-Releases und kontinuierlichen
 * Entwicklungs-Snapshots.
 * </p>
 */
public enum UpdateChannel {

    /**
     * Stabile Meilenstein-Releases über maven.root1.de und GitHub.
     */
    RELEASE,

    /**
     * Kontinuierliche Entwicklungs- und Test-Builds über maven.root1.de und GitHub.
     */
    SNAPSHOT;

    /**
     * Ermittelt den Standard-Kanal anhand der aktuell installierten Version.
     *
     * @param currentVersion Aktuell installierte Version
     * @return {@link #SNAPSHOT}, wenn die Version "-SNAPSHOT" enthält, sonst {@link #RELEASE}
     */
    public static UpdateChannel defaultForVersion(String currentVersion) {
        if (currentVersion != null && currentVersion.toUpperCase().contains("SNAPSHOT")) {
            return SNAPSHOT;
        }
        return RELEASE;
    }
}
