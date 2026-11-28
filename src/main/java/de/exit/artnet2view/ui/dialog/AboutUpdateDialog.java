package de.exit.artnet2view.ui.dialog;

import de.exit.artnet2view.core.model.UpdateChannel;
import de.exit.artnet2view.service.UpdateService;
import de.exit.artnet2view.ui.components.MarkdownView;
import de.exit.artnet2view.ui.theme.LucideIcon;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.awt.Desktop;
import java.net.URI;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;

/**
 * In-App Modal Dialog für das Prüfen und Einspielen von Software-Updates.
 * Exakt nach dem Design und Aufbau von JDMX mit Release- und Snapshot-Kanalwahl.
 */
public class AboutUpdateDialog extends VBox {

    private final Runnable closeCallback;

    private UpdateChannel currentChannel;
    private Label lblTitle;
    private Label lblChannel;
    private Button btnChannelRelease;
    private Button btnChannelSnapshot;
    private Label lblCurTitle;
    private Label lblLatTitle;
    private Label lblCurrentVersion;
    private Label lblLatestVersion;
    private Label lblStatus;
    private ProgressIndicator spinner;
    private MarkdownView markdownChangelog;
    private ProgressBar progressBar;
    private Label lblProgressDetail;
    private HBox actionButtonBox;
    private Button btnClose;
    private Button btnCloseFooter;
    private Button btnUpdate;
    private Button btnRetry;
    private UpdateService.ReleaseInfo lastRelease;
    private boolean isChecking = true;
    private boolean isError = false;

    /**
     * Erstellt den Update-Dialog und startet sofort eine asynchrone Prüfung gegen GitHub.
     *
     * @param closeCallback Callback beim Schließen des Overlays
     */
    public AboutUpdateDialog(Runnable closeCallback) {
        this.closeCallback = closeCallback != null ? closeCallback : () -> {};
        this.currentChannel = UpdateService.isSnapshot() ? UpdateChannel.SNAPSHOT : UpdateChannel.RELEASE;

        getStyleClass().add("settings-dialog-card");
        setMinWidth(520);
        setPrefWidth(550);
        setMaxWidth(580);
        setMaxHeight(Region.USE_PREF_SIZE);
        setSpacing(14);
        setOnMouseClicked(Event::consume);

        buildUi();
        checkForUpdates();
    }

    /**
     * Öffnet den Dialog als modales Overlay.
     *
     * @param showOverlay Callback zur Einblendung des Dialogs
     * @param hideOverlay Callback zum Schließen des Overlays
     */
    public static void show(Consumer<Node> showOverlay, Runnable hideOverlay) {
        if (showOverlay != null) {
            AboutUpdateDialog dialog = new AboutUpdateDialog(hideOverlay);
            showOverlay.accept(dialog);
        }
    }

    private void buildUi() {
        // 1. Header (Icon, Titel, roter Schließen-Button)
        HBox header = buildHeader();

        // 2. Kanal-Umschalter (Release vs. Snapshot)
        HBox channelCard = buildChannelCard();

        // 3. Versions-Kachel (Installiert vs. Neueste Version)
        HBox versionCard = buildVersionCard();

        // 4. Status & Update-Bereich
        VBox statusCard = buildStatusCard();

        // 5. Footer (GitHub Link & Schließen)
        HBox footer = buildFooter();

        getChildren().addAll(header, channelCard, versionCard, statusCard, footer);
    }

    private HBox buildHeader() {
        HBox header = new HBox(10);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("settings-dialog-header");

        Node iconLogo = LucideIcon.create(LucideIcon.ARROW_UP_CIRCLE, 20, "#38BDF8");
        this.lblTitle = new Label("Software-Updates");
        lblTitle.getStyleClass().add("settings-dialog-title");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        this.btnClose = new Button();
        btnClose.getStyleClass().add("modal-close-btn");
        Node closeIcon = LucideIcon.create(LucideIcon.X, 14, "#EF4444");
        btnClose.setGraphic(closeIcon);
        btnClose.setOnAction(e -> close());

        header.getChildren().addAll(iconLogo, lblTitle, spacer, btnClose);
        return header;
    }

    private HBox buildChannelCard() {
        HBox channelCard = new HBox(12);
        channelCard.setAlignment(Pos.CENTER_LEFT);
        channelCard.setPadding(new Insets(10, 16, 10, 16));
        channelCard.setStyle("-fx-background-color: #18181B; -fx-border-color: #27272A; -fx-border-width: 1px; -fx-background-radius: 4px; -fx-border-radius: 4px;");

        this.lblChannel = new Label("UPDATE-KANAL");
        lblChannel.setStyle("-fx-text-fill: #9CA3AF; -fx-font-size: 11px; -fx-font-weight: bold;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox toggleGroup = new HBox(0);
        toggleGroup.setAlignment(Pos.CENTER_RIGHT);

        this.btnChannelRelease = new Button("Release");
        this.btnChannelSnapshot = new Button("Snapshot");

        btnChannelRelease.setOnAction(e -> selectChannel(UpdateChannel.RELEASE));
        btnChannelSnapshot.setOnAction(e -> selectChannel(UpdateChannel.SNAPSHOT));

        toggleGroup.getChildren().addAll(btnChannelRelease, btnChannelSnapshot);
        updateChannelToggleStyles();

        channelCard.getChildren().addAll(lblChannel, spacer, toggleGroup);
        return channelCard;
    }

    private void updateChannelToggleStyles() {
        String activeLeft = "-fx-background-color: #38BDF8; -fx-text-fill: #0F172A; -fx-font-weight: bold; -fx-font-size: 11px; -fx-background-radius: 4px 0 0 4px; -fx-border-color: #38BDF8; -fx-border-radius: 4px 0 0 4px; -fx-padding: 5 14; -fx-cursor: hand;";
        String inactiveLeft = "-fx-background-color: #27272A; -fx-text-fill: #9CA3AF; -fx-font-size: 11px; -fx-background-radius: 4px 0 0 4px; -fx-border-color: #3F3F46; -fx-border-radius: 4px 0 0 4px; -fx-padding: 5 14; -fx-cursor: hand;";

        String activeRight = "-fx-background-color: #38BDF8; -fx-text-fill: #0F172A; -fx-font-weight: bold; -fx-font-size: 11px; -fx-background-radius: 0 4px 4px 0; -fx-border-color: #38BDF8; -fx-border-radius: 0 4px 4px 0; -fx-padding: 5 14; -fx-cursor: hand;";
        String inactiveRight = "-fx-background-color: #27272A; -fx-text-fill: #9CA3AF; -fx-font-size: 11px; -fx-background-radius: 0 4px 4px 0; -fx-border-color: #3F3F46; -fx-border-radius: 0 4px 4px 0; -fx-padding: 5 14; -fx-cursor: hand;";

        if (currentChannel == UpdateChannel.RELEASE) {
            btnChannelRelease.setStyle(activeLeft);
            btnChannelSnapshot.setStyle(inactiveRight);
        } else {
            btnChannelRelease.setStyle(inactiveLeft);
            btnChannelSnapshot.setStyle(activeRight);
        }
    }

    private void selectChannel(UpdateChannel newChannel) {
        if (newChannel == null || newChannel == this.currentChannel) {
            return;
        }
        this.currentChannel = newChannel;
        updateChannelToggleStyles();
        checkForUpdates();
    }

    private HBox buildVersionCard() {
        HBox versionCard = new HBox(16);
        versionCard.setAlignment(Pos.CENTER_LEFT);
        versionCard.setPadding(new Insets(12, 16, 12, 16));
        versionCard.setStyle("-fx-background-color: #18181B; -fx-border-color: #27272A; -fx-border-width: 1px; -fx-background-radius: 4px; -fx-border-radius: 4px;");

        // Installierte Version
        VBox curBox = new VBox(2);
        this.lblCurTitle = new Label("INSTALLIERTE VERSION");
        lblCurTitle.setStyle("-fx-text-fill: #9CA3AF; -fx-font-size: 10px; -fx-font-weight: bold;");
        this.lblCurrentVersion = new Label("v" + UpdateService.CURRENT_VERSION);
        lblCurrentVersion.setStyle("-fx-text-fill: #F3F4F6; -fx-font-size: 14px; -fx-font-weight: bold;");
        curBox.getChildren().addAll(lblCurTitle, lblCurrentVersion);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        // Neueste Version auf GitHub
        VBox latBox = new VBox(2);
        latBox.setAlignment(Pos.CENTER_RIGHT);
        this.lblLatTitle = new Label(currentChannel == UpdateChannel.SNAPSHOT ? "NEUESTER SNAPSHOT" : "NEUESTE VERSION");
        lblLatTitle.setStyle("-fx-text-fill: #9CA3AF; -fx-font-size: 10px; -fx-font-weight: bold;");
        this.lblLatestVersion = new Label("Prüfe...");
        lblLatestVersion.setStyle("-fx-text-fill: #38BDF8; -fx-font-size: 14px; -fx-font-weight: bold;");
        latBox.getChildren().addAll(lblLatTitle, lblLatestVersion);

        versionCard.getChildren().addAll(curBox, spacer, latBox);
        return versionCard;
    }

    private VBox buildStatusCard() {
        VBox statusCard = new VBox(10);
        statusCard.setPadding(new Insets(12, 16, 12, 16));
        statusCard.setStyle("-fx-background-color: #18181B; -fx-border-color: #27272A; -fx-border-width: 1px; -fx-background-radius: 4px; -fx-border-radius: 4px;");

        // Status-Zeile mit Spinner
        HBox statusRow = new HBox(10);
        statusRow.setAlignment(Pos.CENTER_LEFT);

        this.spinner = new ProgressIndicator();
        spinner.setMaxSize(16, 16);
        spinner.setMinSize(16, 16);
        spinner.setPrefSize(16, 16);
        spinner.setStyle("-fx-progress-color: #38BDF8;");

        this.lblStatus = new Label("Prüfe auf Updates...");
        lblStatus.setStyle("-fx-text-fill: #F3F4F6; -fx-font-size: 12px;");
        statusRow.getChildren().addAll(spinner, lblStatus);

        // Changelog / Release Notes als native MarkdownView
        this.markdownChangelog = new MarkdownView();
        markdownChangelog.setMaxHeight(200);
        markdownChangelog.setPrefHeight(180);
        markdownChangelog.setVisible(false);
        markdownChangelog.setManaged(false);

        // Fortschrittsbalken für Download
        this.progressBar = new ProgressBar(0);
        progressBar.setMaxWidth(Double.MAX_VALUE);
        progressBar.setStyle("-fx-accent: #38BDF8;");
        progressBar.setVisible(false);
        progressBar.setManaged(false);

        this.lblProgressDetail = new Label();
        lblProgressDetail.setStyle("-fx-text-fill: #9CA3AF; -fx-font-size: 11px;");
        lblProgressDetail.setVisible(false);
        lblProgressDetail.setManaged(false);

        // Aktionsbuttons
        this.actionButtonBox = new HBox(8);
        actionButtonBox.setAlignment(Pos.CENTER_RIGHT);

        statusCard.getChildren().addAll(statusRow, markdownChangelog, progressBar, lblProgressDetail, actionButtonBox);
        return statusCard;
    }

    private HBox buildFooter() {
        HBox footer = new HBox(10);
        footer.setAlignment(Pos.CENTER_LEFT);

        Button btnGithub = new Button("GitHub");
        btnGithub.getStyleClass().add("patch-cancel-btn");
        btnGithub.setGraphic(LucideIcon.create(LucideIcon.EXTERNAL_LINK, 13, "#9CA3AF"));
        btnGithub.setOnAction(e -> openUrl(UpdateService.REPO_URL));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        this.btnCloseFooter = new Button("Schließen");
        btnCloseFooter.getStyleClass().add("patch-cancel-btn");
        btnCloseFooter.setOnAction(e -> close());

        footer.getChildren().addAll(btnGithub, spacer, btnCloseFooter);
        return footer;
    }

    public void checkForUpdates() {
        this.isChecking = true;
        this.isError = false;
        spinner.setVisible(true);
        spinner.setManaged(true);
        lblStatus.setText("Prüfe auf Updates...");
        lblStatus.setStyle("-fx-text-fill: #F3F4F6; -fx-font-size: 12px;");
        lblLatestVersion.setText("Prüfe...");
        lblLatTitle.setText(currentChannel == UpdateChannel.SNAPSHOT ? "NEUESTER SNAPSHOT" : "NEUESTE VERSION");
        markdownChangelog.setVisible(false);
        markdownChangelog.setManaged(false);
        progressBar.setVisible(false);
        progressBar.setManaged(false);
        lblProgressDetail.setVisible(false);
        lblProgressDetail.setManaged(false);
        actionButtonBox.getChildren().clear();

        UpdateService.checkLatestRelease(currentChannel)
                .thenAccept(release -> Platform.runLater(() -> applyReleaseResult(release)))
                .exceptionally(ex -> {
                    Platform.runLater(() -> applyErrorResult(ex.getMessage()));
                    return null;
                });
    }

    private void applyReleaseResult(UpdateService.ReleaseInfo release) {
        this.isChecking = false;
        this.isError = false;
        this.lastRelease = release;
        spinner.setVisible(false);
        spinner.setManaged(false);

        if (release.channel() == UpdateChannel.SNAPSHOT) {
            String ts = formatTimestamp(release.publishedAt());
            lblLatestVersion.setText("Snapshot" + (ts.isEmpty() ? "" : " (" + ts + ")"));
            lblLatTitle.setText("NEUESTER SNAPSHOT");
        } else {
            lblLatestVersion.setText(release.tagName());
            lblLatTitle.setText("NEUESTE VERSION");
        }

        if (release.isNewer()) {
            if (release.channel() == UpdateChannel.RELEASE && UpdateService.isSnapshot()) {
                lblStatus.setText("Auf stabiles Release wechseln: " + release.tagName());
            } else if (release.channel() == UpdateChannel.SNAPSHOT && !UpdateService.isSnapshot()) {
                lblStatus.setText("Auf Snapshot-Kanal wechseln");
            } else {
                lblStatus.setText("Neue Version verfügbar: " + release.tagName());
            }
            lblStatus.setStyle("-fx-text-fill: #38BDF8; -fx-font-size: 12px; -fx-font-weight: bold;");

            if (release.body() != null && !release.body().isBlank()) {
                markdownChangelog.setMarkdown(release.body());
                markdownChangelog.setVisible(true);
                markdownChangelog.setManaged(true);
            }

            String btnText;
            if (release.channel() == UpdateChannel.RELEASE && UpdateService.isSnapshot()) {
                btnText = "Auf Release wechseln";
            } else if (release.channel() == UpdateChannel.SNAPSHOT && !UpdateService.isSnapshot()) {
                btnText = "Auf Snapshot wechseln";
            } else {
                btnText = "Jetzt aktualisieren";
            }
            this.btnUpdate = new Button(btnText);
            btnUpdate.setStyle("-fx-background-color: #38BDF8; -fx-text-fill: #0F172A; -fx-font-weight: bold; -fx-background-radius: 4px; -fx-padding: 6 12; -fx-cursor: hand;");
            btnUpdate.setGraphic(LucideIcon.create(LucideIcon.DOWNLOAD, 14, "#0F172A"));

            btnUpdate.setOnAction(e -> {
                btnUpdate.setDisable(true);
                progressBar.setVisible(true);
                progressBar.setManaged(true);
                lblProgressDetail.setVisible(true);
                lblProgressDetail.setManaged(true);

                UpdateService.performUpdate(
                        release,
                        progress -> Platform.runLater(() -> {
                            if (progress >= 0) {
                                progressBar.setProgress(progress);
                            }
                        }),
                        status -> Platform.runLater(() -> {
                            lblProgressDetail.setText(status);
                        })
                ).exceptionally(ex -> {
                    Platform.runLater(() -> {
                        btnUpdate.setDisable(false);
                        lblProgressDetail.setText("Update fehlgeschlagen: " + ex.getMessage());
                        lblProgressDetail.setStyle("-fx-text-fill: #EF4444;");
                    });
                    return null;
                });
            });

            actionButtonBox.getChildren().setAll(btnUpdate);
        } else {
            lblStatus.setText("artnet2view ist auf dem neuesten Stand.");
            lblStatus.setStyle("-fx-text-fill: #10B981; -fx-font-size: 12px; -fx-font-weight: bold;");

            this.btnRetry = new Button("Erneut prüfen");
            btnRetry.getStyleClass().add("patch-cancel-btn");
            btnRetry.setGraphic(LucideIcon.create(LucideIcon.REFRESH_CW, 13, "#9CA3AF"));
            btnRetry.setOnAction(e -> checkForUpdates());

            actionButtonBox.getChildren().setAll(btnRetry);
        }
    }

    private void applyErrorResult(String errorMessage) {
        this.isChecking = false;
        this.isError = true;
        spinner.setVisible(false);
        spinner.setManaged(false);
        lblLatestVersion.setText("Fehler");
        lblStatus.setText("Update-Prüfung fehlgeschlagen. Keine Verbindung zu GitHub.");
        lblStatus.setStyle("-fx-text-fill: #EF4444; -fx-font-size: 12px;");

        this.btnRetry = new Button("Erneut prüfen");
        btnRetry.getStyleClass().add("patch-cancel-btn");
        btnRetry.setGraphic(LucideIcon.create(LucideIcon.REFRESH_CW, 13, "#9CA3AF"));
        btnRetry.setOnAction(e -> checkForUpdates());

        actionButtonBox.getChildren().setAll(btnRetry);
    }

    private String formatTimestamp(String iso) {
        if (iso == null || iso.isBlank()) return "";
        try {
            Instant instant = Instant.parse(iso);
            DateTimeFormatter dtf = DateTimeFormatter
                    .ofPattern("dd.MM.yyyy HH:mm")
                    .withZone(ZoneId.systemDefault());
            return dtf.format(instant);
        } catch (Exception e) {
            return "";
        }
    }

    private void openUrl(String url) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(new URI(url));
            } else {
                new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", url).start();
            }
        } catch (Exception ex) {
            // Ignored
        }
    }

    private void close() {
        closeCallback.run();
    }

    public UpdateChannel getCurrentChannel() {
        return currentChannel;
    }

    public Button getBtnChannelRelease() {
        return btnChannelRelease;
    }

    public Button getBtnChannelSnapshot() {
        return btnChannelSnapshot;
    }

    public Label getLblCurrentVersion() {
        return lblCurrentVersion;
    }

    public Label getLblLatestVersion() {
        return lblLatestVersion;
    }

    public Label getLblStatus() {
        return lblStatus;
    }

    public Button getBtnClose() {
        return btnClose;
    }
}
