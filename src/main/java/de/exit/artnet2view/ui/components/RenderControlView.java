package de.exit.artnet2view.ui.components;

import de.exit.artnet2view.ui.theme.LucideIcon;
import de.exit.artnet2view.ui.theme.ThemeConstants;
import javafx.application.Platform;
import java.util.function.Consumer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Center dashboard view inside the JavaFX window, replacing the 3D Stage canvas.
 * Provides controls to launch and stop the external high-performance LWJGL 3D stage visualizer,
 * along with project summaries and live Art-Net status.
 * Contains no DMX faders or desk controls, keeping the interface focused and clutter-free.
 */
public class RenderControlView extends StackPane {

    private final Button renderButton;
    private final Label statusBadge;
    private final Slider hazeSlider;
    private final Label hazeValueLabel;
    private final Label projectSummaryLabel;
    private final Label fixtureCountLabel;
    private final Label trussCountLabel;
    private final Label artNetFpsLabel;
    private final Label universeCountLabel;

    private boolean visualizerRunning = false;
    private Runnable onToggleRender;
    private Consumer<Float> onHazeChanged;

    /**
     * Constructs the RenderControlView dashboard.
     */
    public RenderControlView() {
        setStyle("-fx-background-color: " + ThemeConstants.BG_BASE + ";");

        VBox contentBox = new VBox(24);
        contentBox.setAlignment(Pos.CENTER);
        contentBox.setMaxWidth(620);
        contentBox.setPadding(new Insets(32));

        // Header Section
        VBox titleBox = new VBox(8);
        titleBox.setAlignment(Pos.CENTER);

        Label titleLabel = new Label("3D Stage Visualizer");
        titleLabel.setStyle("-fx-text-fill: #FFFFFF; -fx-font-size: 26px; -fx-font-weight: bold;");

        Label subtitleLabel = new Label("Unbegrenzte Lichtquellen & volumetrische Beams via LWJGL 3.3 OpenGL 3.3 Core Profile");
        subtitleLabel.setStyle("-fx-text-fill: #A0A0A0; -fx-font-size: 13px;");

        titleBox.getChildren().addAll(titleLabel, subtitleLabel);

        // Status Card
        VBox card = new VBox(20);
        card.setStyle(
                "-fx-background-color: " + ThemeConstants.BG_CARD + ";" +
                "-fx-background-radius: 8px;" +
                "-fx-border-color: " + ThemeConstants.BORDER_COLOR + ";" +
                "-fx-border-width: 1px;" +
                "-fx-border-radius: 8px;" +
                "-fx-padding: 24px;"
        );
        card.setAlignment(Pos.CENTER);

        // Visualizer Status Badge
        this.statusBadge = new Label("Visualizer: Bereit");
        statusBadge.setStyle(
                "-fx-background-color: #27272A;" +
                "-fx-text-fill: #A0A0A0;" +
                "-fx-font-size: 12px;" +
                "-fx-font-weight: bold;" +
                "-fx-padding: 6px 14px;" +
                "-fx-background-radius: 12px;"
        );

        // Big Render Button
        this.renderButton = new Button("Render Stage starten");
        renderButton.setGraphic(new LucideIcon("play", 20, Color.web("#121212")));
        renderButton.setStyle(
                "-fx-background-color: " + ThemeConstants.PRIMARY_COLOR + ";" +
                "-fx-text-fill: #121212;" +
                "-fx-font-size: 16px;" +
                "-fx-font-weight: bold;" +
                "-fx-padding: 14px 32px;" +
                "-fx-background-radius: 6px;" +
                "-fx-cursor: hand;"
        );
        renderButton.setOnAction(e -> {
            if (onToggleRender != null) {
                onToggleRender.run();
            }
        });

        // Project Summary Grid
        GridPane infoGrid = new GridPane();
        infoGrid.setHgap(20);
        infoGrid.setVgap(12);
        infoGrid.setAlignment(Pos.CENTER);

        Label pTitle = createHeaderLabel("Aktives Projekt:");
        this.projectSummaryLabel = createValueLabel("Standard Rig");

        Label fTitle = createHeaderLabel("Fixtures:");
        this.fixtureCountLabel = createValueLabel("0");

        Label tTitle = createHeaderLabel("Traversen:");
        this.trussCountLabel = createValueLabel("0");

        Label aTitle = createHeaderLabel("Art-Net Rate:");
        this.artNetFpsLabel = createValueLabel("0 fps");

        Label uTitle = createHeaderLabel("Universen:");
        this.universeCountLabel = createValueLabel("1");

        infoGrid.add(pTitle, 0, 0);
        infoGrid.add(projectSummaryLabel, 1, 0);
        infoGrid.add(fTitle, 0, 1);
        infoGrid.add(fixtureCountLabel, 1, 1);
        infoGrid.add(tTitle, 0, 2);
        infoGrid.add(trussCountLabel, 1, 2);
        infoGrid.add(aTitle, 0, 3);
        infoGrid.add(artNetFpsLabel, 1, 3);
        infoGrid.add(uTitle, 0, 4);
        infoGrid.add(universeCountLabel, 1, 4);

        Label hazeLabel = createHeaderLabel("Haze");
        this.hazeSlider = new Slider(0.0, 1.0, 0.35);
        this.hazeSlider.setBlockIncrement(0.05);
        this.hazeSlider.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(this.hazeSlider, Priority.ALWAYS);

        this.hazeValueLabel = createValueLabel("35 %");
        this.hazeValueLabel.setMinWidth(44);
        this.hazeValueLabel.setAlignment(Pos.CENTER_RIGHT);

        this.hazeSlider.valueProperty().addListener((obs, oldVal, newVal) -> {
            float density = newVal.floatValue();
            this.hazeValueLabel.setText(Math.round(density * 100.0f) + " %");
            if (onHazeChanged != null) {
                onHazeChanged.accept(density);
            }
        });

        HBox hazeRow = new HBox(12, hazeLabel, hazeSlider, hazeValueLabel);
        hazeRow.setAlignment(Pos.CENTER_LEFT);
        hazeRow.setMaxWidth(Double.MAX_VALUE);

        card.getChildren().addAll(statusBadge, renderButton, hazeRow, infoGrid);
        contentBox.getChildren().addAll(titleBox, card);
        getChildren().add(contentBox);
    }

    /**
     * Returns the Haze slider control.
     *
     * @return the Haze slider
     */
    public Slider getHazeSlider() {
        return hazeSlider;
    }

    /**
     * Returns the current Haze density in range [0.0, 1.0].
     *
     * @return current Haze density
     */
    public float getHazeDensity() {
        return (float) hazeSlider.getValue();
    }

    /**
     * Sets the callback invoked whenever the Haze slider value changes.
     *
     * @param onHazeChanged callback receiving the new Haze density in [0.0, 1.0]
     */
    public void setOnHazeChanged(Consumer<Float> onHazeChanged) {
        this.onHazeChanged = onHazeChanged;
    }

    private Label createHeaderLabel(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-text-fill: #A0A0A0; -fx-font-size: 13px;");
        return label;
    }

    private Label createValueLabel(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-text-fill: #FFFFFF; -fx-font-size: 13px; -fx-font-weight: bold;");
        return label;
    }

    private void runOnFxThread(Runnable action) {
        if (Platform.isFxApplicationThread()) {
            action.run();
        } else {
            CountDownLatch latch = new CountDownLatch(1);
            Platform.runLater(() -> {
                try {
                    action.run();
                } finally {
                    latch.countDown();
                }
            });
            try {
                latch.await(2, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /**
     * Sets callback invoked when the user clicks the render stage button.
     *
     * @param onToggleRender action runnable
     */
    public void setOnToggleRender(Runnable onToggleRender) {
        this.onToggleRender = onToggleRender;
    }

    /**
     * Updates UI state reflecting whether the LWJGL visualizer window is running.
     *
     * @param running true if running, false if closed
     */
    public void setVisualizerRunning(boolean running) {
        this.visualizerRunning = running;
        runOnFxThread(() -> {
            if (running) {
                renderButton.setText("Render Stage stoppen");
                renderButton.setGraphic(new LucideIcon("square", 20, Color.WHITE));
                renderButton.setStyle(
                        "-fx-background-color: #E53935;" +
                        "-fx-text-fill: #FFFFFF;" +
                        "-fx-font-size: 16px;" +
                        "-fx-font-weight: bold;" +
                        "-fx-padding: 14px 32px;" +
                        "-fx-background-radius: 6px;" +
                        "-fx-cursor: hand;"
                );
                statusBadge.setText("Visualizer: Aktiv (OpenGL 3.3 Core)");
                statusBadge.setStyle(
                        "-fx-background-color: #004D40;" +
                        "-fx-text-fill: #00E676;" +
                        "-fx-font-size: 12px;" +
                        "-fx-font-weight: bold;" +
                        "-fx-padding: 6px 14px;" +
                        "-fx-background-radius: 12px;"
                );
            } else {
                renderButton.setText("Render Stage starten");
                renderButton.setGraphic(new LucideIcon("play", 20, Color.web("#121212")));
                renderButton.setStyle(
                        "-fx-background-color: " + ThemeConstants.PRIMARY_COLOR + ";" +
                        "-fx-text-fill: #121212;" +
                        "-fx-font-size: 16px;" +
                        "-fx-font-weight: bold;" +
                        "-fx-padding: 14px 32px;" +
                        "-fx-background-radius: 6px;" +
                        "-fx-cursor: hand;"
                );
                statusBadge.setText("Visualizer: Bereit");
                statusBadge.setStyle(
                        "-fx-background-color: #27272A;" +
                        "-fx-text-fill: #A0A0A0;" +
                        "-fx-font-size: 12px;" +
                        "-fx-font-weight: bold;" +
                        "-fx-padding: 6px 14px;" +
                        "-fx-background-radius: 12px;"
                );
            }
        });
    }

    /**
     * @return true if the visualizer is currently active
     */
    public boolean isVisualizerRunning() {
        return visualizerRunning;
    }

    /**
     * Updates project statistics in the dashboard.
     *
     * @param projectName project title
     * @param fixtureCount number of configured fixtures
     * @param trussCount number of configured trusses
     */
    public void setProjectSummary(String projectName, int fixtureCount, int trussCount) {
        runOnFxThread(() -> {
            projectSummaryLabel.setText(projectName != null ? projectName : "-");
            fixtureCountLabel.setText(String.valueOf(fixtureCount));
            trussCountLabel.setText(String.valueOf(trussCount));
        });
    }

    /**
     * Updates Art-Net receiving statistics in the dashboard.
     *
     * @param fps packet rate per second
     * @param universes number of active universes
     */
    public void setArtNetStatistics(int fps, int universes) {
        runOnFxThread(() -> {
            artNetFpsLabel.setText(fps + " fps");
            universeCountLabel.setText(String.valueOf(universes));
        });
    }

    public Button getRenderButton() {
        return renderButton;
    }

    public Label getProjectSummaryLabel() {
        return projectSummaryLabel;
    }

    public Label getFixtureCountLabel() {
        return fixtureCountLabel;
    }

    public Label getTrussCountLabel() {
        return trussCountLabel;
    }

    public Label getStatusBadge() {
        return statusBadge;
    }
}
