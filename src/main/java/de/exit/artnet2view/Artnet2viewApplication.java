package de.exit.artnet2view;

import de.exit.artnet2view.core.artnet.DmxUniverseBuffer;
import de.exit.artnet2view.core.model.Fixture;
import de.exit.artnet2view.core.model.RigProject;
import de.exit.artnet2view.service.A2vProjectService;
import de.exit.artnet2view.service.ArtNetService;
import de.exit.artnet2view.service.DatabaseService;
import de.exit.artnet2view.service.FixtureLibraryService;
import de.exit.artnet2view.service.LwjglVisualizerService;
import de.exit.artnet2view.service.RigRepository;
import de.exit.artnet2view.service.RigService;
import de.exit.artnet2view.ui.components.RenderControlView;
import de.exit.artnet2view.ui.components.RightDockView;
import de.exit.artnet2view.ui.dialog.AboutUpdateDialog;
import de.exit.artnet2view.ui.menu.BrandActionMenu;
import de.exit.artnet2view.ui.theme.LucideIcon;
import de.exit.artnet2view.ui.theme.ThemeConstants;
import javafx.animation.AnimationTimer;
import javafx.animation.FadeTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.File;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Main application entry point for the ArtNet2View Lighting Rig Visualizer.
 * Connects UDP Art-Net receiving, H2 local database, .a2v project file system,
 * high-performance external LWJGL OpenGL 3D stage window, and interactive project/fixture management.
 */
public class Artnet2viewApplication extends Application {

    private DatabaseService databaseService;
    private RigRepository rigRepository;
    private RigService rigService;
    private ArtNetService artNetService;
    private A2vProjectService a2vProjectService;
    private FixtureLibraryService fixtureLibraryService;
    private LwjglVisualizerService visualizerService;

    private RenderControlView renderControlView;
    private RightDockView rightDockView;
    private AnimationTimer demoTimer;
    private Stage primaryStage;
    private StackPane overlayPane;
    private File currentA2vFile;

    private boolean demoModeActive = false;
    private double demoTick = 0;
    private final AtomicLong nextEntityId = new AtomicLong(100);

    @Override
    public void start(Stage primaryStage) {
        this.primaryStage = primaryStage;
        primaryStage.setTitle("artnet2view - 3D Lighting Stage Visualizer");

        // Initialize Core Services
        this.databaseService = new DatabaseService();
        this.rigRepository = new RigRepository(databaseService);
        this.rigService = new RigService(rigRepository);
        this.a2vProjectService = new A2vProjectService();
        this.fixtureLibraryService = new FixtureLibraryService();
        this.artNetService = new ArtNetService(new DmxUniverseBuffer(), 6454);
        this.artNetService.start();

        // Initialize LWJGL OpenGL Visualizer Service
        this.visualizerService = new LwjglVisualizerService();

        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color: " + ThemeConstants.BG_BASE + ";");

        // Center: Render Control Dashboard
        this.renderControlView = new RenderControlView();
        renderControlView.setOnToggleRender(() -> {
            if (visualizerService.isVisualizerRunning()) {
                visualizerService.stopVisualizer();
            } else {
                visualizerService.startVisualizer(rigService.getActiveProject(), artNetService.getBuffer());
            }
        });
        visualizerService.setOnStatusChanged(renderControlView::setVisualizerRunning);
        renderControlView.setOnHazeChanged(visualizerService::setHazeDensity);
        root.setCenter(renderControlView);

        // Right Dock: Project Explorer & Fixture Inspector
        this.rightDockView = new RightDockView(
                rigService,
                fixtureLibraryService,
                this::showOverlay,
                this::hideOverlay,
                this::onFixtureUpdated,
                this::reloadStageFromProject,
                nextEntityId::incrementAndGet
        );
        root.setRight(rightDockView);

        // Selection listeners for explorer sync
        rigService.selectedFixturesProperty().addListener((javafx.collections.ListChangeListener<Fixture>) c -> {
            if (rightDockView != null) {
                rightDockView.syncExplorerSelection();
            }
        });
        rigService.selectedTrussProperty().addListener((obs, oldT, newT) -> {
            if (rightDockView != null) {
                rightDockView.syncExplorerSelection();
            }
        });

        // Load Default Stage Setup
        initDefaultStage();

        // Top Header Bar with Brand Action Menu
        HBox header = createHeader();
        root.setTop(header);

        // Demo Timer for animated lighting patterns when Demo Mode is active
        this.demoTimer = new AnimationTimer() {
            private long lastFrameNanos = 0L;

            @Override
            public void handle(long now) {
                if (now - lastFrameNanos < 16_000_000L) {
                    return;
                }
                lastFrameNanos = now;
                if (demoModeActive) {
                    runDemoFrame();
                }
            }
        };
        this.demoTimer.start();

        // Modal Overlay Pane
        overlayPane = new StackPane();
        overlayPane.setStyle("-fx-background-color: rgba(0, 0, 0, 0.65);");
        overlayPane.setAlignment(Pos.CENTER);
        overlayPane.setVisible(false);
        overlayPane.setManaged(false);
        overlayPane.setOnMouseClicked(e -> {
            if (e.getTarget() == overlayPane) {
                hideOverlay();
            }
        });

        StackPane appRoot = new StackPane(root, overlayPane);
        Scene scene = new Scene(appRoot, 1280, 800);
        scene.getStylesheets().add(getClass().getResource("/de/exit/artnet2view/styles/dark-theme.css").toExternalForm());
        scene.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE && overlayPane.isVisible()) {
                hideOverlay();
                e.consume();
                return;
            }

            if (overlayPane.isVisible()) {
                return;
            }

            if (scene.getFocusOwner() instanceof javafx.scene.control.TextInputControl) {
                return;
            }

            // Delete / Backspace: Delete selected fixture or truss
            if (e.getCode() == KeyCode.DELETE || e.getCode() == KeyCode.BACK_SPACE) {
                if (rigService.deleteSelection()) {
                    reloadStageFromProject();
                    e.consume();
                }
                return;
            }

            // Ctrl+A / Cmd+A: Select all fixtures
            if ((e.isControlDown() || e.isShortcutDown()) && e.getCode() == KeyCode.A) {
                rigService.setSelectedFixtures(rigService.getActiveProject().getFixtures());
                e.consume();
                return;
            }

            // Ctrl+C / Cmd+C: Copy selected fixture(s) or truss
            if ((e.isControlDown() || e.isShortcutDown()) && e.getCode() == KeyCode.C) {
                if (!rigService.getSelectedFixtures().isEmpty() || rigService.getSelectedTruss() != null) {
                    rigService.copySelection();
                    e.consume();
                }
            }

            // Ctrl+V / Cmd+V: Paste at the position of the currently selected element
            if ((e.isControlDown() || e.isShortcutDown()) && e.getCode() == KeyCode.V) {
                if (rigService.hasCopiedItem()) {
                    boolean pasted = rigService.pasteSelection(nextEntityId::incrementAndGet);
                    if (pasted) {
                        reloadStageFromProject();
                        rightDockView.showInspectorTab();
                        e.consume();
                    }
                }
            }
        });

        primaryStage.setScene(scene);
        primaryStage.setOnCloseRequest(e -> shutdown());
        primaryStage.show();
    }

    private void onFixtureUpdated(Fixture fixture) {
        if (visualizerService != null) {
            visualizerService.updateProject(rigService.getActiveProject());
        }
    }

    private void initDefaultStage() {
        RigProject project = rigService.getActiveProject();
        project.clearAll();
        reloadStageFromProject();
    }

    private void reloadStageFromProject() {
        RigProject project = rigService.getActiveProject();

        if (visualizerService != null) {
            visualizerService.updateProject(project);
        }

        if (renderControlView != null && project != null) {
            renderControlView.setProjectSummary(project.getName(), project.getFixtures().size(), project.getTrusses().size());
        }

        if (rightDockView != null) {
            rightDockView.rebuildExplorer();
        }
    }

    private HBox createHeader() {
        HBox header = new HBox(12);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(8, 16, 8, 16));
        header.setStyle("-fx-background-color: " + ThemeConstants.BG_CARD + "; -fx-border-color: " + ThemeConstants.BORDER_COLOR + "; -fx-border-width: 0 0 1 0;");

        // Brand & Title Button with Dropdown Menu
        Button brandBtn = new Button("artnet2view");
        brandBtn.setGraphic(LucideIcon.create(LucideIcon.BOX, 18, "#FFFFFF"));
        brandBtn.getStyleClass().add("brand-button");
        brandBtn.setCursor(Cursor.HAND);
        brandBtn.setContentDisplay(ContentDisplay.LEFT);
        brandBtn.setGraphicTextGap(8);

        BrandActionMenu brandMenu = new BrandActionMenu();
        brandBtn.setOnAction(e -> {
            if (brandMenu.isShowing()) {
                brandMenu.hide();
            } else {
                Bounds bounds = brandBtn.localToScreen(brandBtn.getBoundsInLocal());
                if (bounds != null && brandBtn.getScene() != null && brandBtn.getScene().getWindow() != null) {
                    brandMenu.show(brandBtn.getScene().getWindow(), bounds.getMinX(), bounds.getMaxY() + 4);
                }
            }
        });

        brandMenu.setAction("new", this::handleNewProject);
        brandMenu.setAction("open", this::handleOpenProject);
        brandMenu.setAction("template_u_truss", this::handleLoadUTrussTemplate);
        brandMenu.setAction("save", this::handleSaveProject);
        brandMenu.setAction("save_as", this::handleSaveAsProject);
        brandMenu.setAction("check_updates", () -> AboutUpdateDialog.show(this::showOverlay, this::hideOverlay));
        brandMenu.setAction("fullscreen", () -> {
            if (primaryStage != null) {
                primaryStage.setFullScreen(!primaryStage.isFullScreen());
            }
        });
        brandMenu.setAction("exit", () -> {
            shutdown();
            Platform.exit();
            System.exit(0);
        });

        // Demo Mode Toggle Button
        ToggleButton demoBtn = new ToggleButton("Demo Mode");
        demoBtn.setOnAction(e -> {
            demoModeActive = demoBtn.isSelected();
            if (!demoModeActive) {
                artNetService.getBuffer().clear();
            }
        });

        // Spacer
        HBox spacer = new HBox();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        // Telemetry Pill
        HBox telemetry = new HBox(6);
        telemetry.setAlignment(Pos.CENTER);
        telemetry.setPadding(new Insets(4, 10, 4, 10));
        telemetry.setStyle("-fx-background-color: " + ThemeConstants.BG_BASE + "; -fx-border-color: " + ThemeConstants.BORDER_COLOR + "; -fx-border-radius: 4px;");
        Label statusDot = new Label("●");
        statusDot.setStyle("-fx-text-fill: " + ThemeConstants.STATUS_ONLINE + "; -fx-font-size: 10px;");
        Label telemetryText = new Label("UDP: 6454 • 0 FPS");
        telemetryText.setStyle("-fx-font-size: 11px; -fx-text-fill: #B0BEC5;");
        artNetService.fpsProperty().addListener((obs, oldVal, newVal) -> {
            telemetryText.setText(String.format("UDP: %d • %.0f FPS", artNetService.getPort(), newVal.doubleValue()));
            if (renderControlView != null) {
                renderControlView.setArtNetStatistics(newVal.intValue(), 1);
            }
        });
        telemetry.getChildren().addAll(statusDot, telemetryText);

        header.getChildren().addAll(
                brandBtn,
                new Separator(javafx.geometry.Orientation.VERTICAL),
                demoBtn,
                spacer,
                telemetry
        );
        return header;
    }

    private void showOverlay(Node content) {
        if (overlayPane == null || content == null) {
            return;
        }
        overlayPane.getChildren().setAll(content);
        overlayPane.setOpacity(0);
        overlayPane.setManaged(true);
        overlayPane.setVisible(true);

        FadeTransition fade = new FadeTransition(Duration.millis(140), overlayPane);
        fade.setFromValue(0);
        fade.setToValue(1);
        fade.play();
    }

    private void hideOverlay() {
        if (overlayPane == null) {
            return;
        }
        overlayPane.setVisible(false);
        overlayPane.setManaged(false);
        overlayPane.getChildren().clear();
    }

    private void shutdown() {
        if (visualizerService != null) {
            visualizerService.stopVisualizer();
        }
        if (demoTimer != null) {
            demoTimer.stop();
        }
        if (artNetService != null) {
            artNetService.stop();
        }
        if (databaseService != null) {
            databaseService.close();
        }
    }

    private void handleNewProject() {
        this.currentA2vFile = null;
        rigService.createNewProject("Neues Projekt");
        reloadStageFromProject();
    }

    private void handleLoadUTrussTemplate() {
        RigProject project = A2vProjectService.createSporthalleUTrussProject();
        rigService.setActiveProject(project);
        this.currentA2vFile = new File("sporthalle_u_traverse.a2v");
        reloadStageFromProject();
    }

    private void handleOpenProject() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Projekt öffnen (*.a2v)");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter(A2vProjectService.FILE_DESCRIPTION, "*" + A2vProjectService.FILE_EXTENSION));
        File file = fc.showOpenDialog(primaryStage);
        if (file != null) {
            try {
                RigProject loaded = a2vProjectService.loadFromFile(file);
                rigService.setActiveProject(loaded);
                this.currentA2vFile = file;
                reloadStageFromProject();
            } catch (Exception ex) {
                showError("Fehler beim Öffnen", "Das Projekt konnte nicht geladen werden:\n" + ex.getMessage());
            }
        }
    }

    private void handleSaveProject() {
        if (currentA2vFile == null) {
            handleSaveAsProject();
        } else {
            try {
                a2vProjectService.saveToFile(rigService.getActiveProject(), currentA2vFile);
                rigService.saveActiveProject();
            } catch (Exception ex) {
                showError("Fehler beim Speichern", "Das Projekt konnte nicht gespeichert werden:\n" + ex.getMessage());
            }
        }
    }

    private void handleSaveAsProject() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Projekt speichern unter... (*.a2v)");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter(A2vProjectService.FILE_DESCRIPTION, "*" + A2vProjectService.FILE_EXTENSION));
        fc.setInitialFileName("meine_buehne.a2v");

        File file = fc.showSaveDialog(primaryStage);
        if (file != null) {
            try {
                a2vProjectService.saveToFile(rigService.getActiveProject(), file);
                rigService.saveActiveProject();
                this.currentA2vFile = file;
            } catch (Exception ex) {
                showError("Fehler beim Speichern", "Das Projekt konnte nicht gespeichert werden:\n" + ex.getMessage());
            }
        }
    }

    private void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    private void runDemoFrame() {
        demoTick += 0.04;
        DmxUniverseBuffer buf = artNetService.getBuffer();
        RigProject project = rigService.getActiveProject();

        if (project != null && !project.getFixtures().isEmpty()) {
            List<Fixture> list = project.getFixtures();
            for (int i = 0; i < list.size(); i++) {
                Fixture f = list.get(i);
                int u = f.universe();
                int start = f.startChannel();
                double phase = demoTick + (i * 0.7);

                int r = (int) (127 + 127 * Math.sin(phase));
                int g = (int) (127 + 127 * Math.sin(phase + 2.09));
                int b = (int) (127 + 127 * Math.sin(phase + 4.18));
                int a = (int) (80 + 80 * Math.cos(phase * 0.8));

                if (f.dmxMode() != null && f.dmxMode().getChannelCount() == 5) {
                    // Cameo Flat Pro 7 (5CH: Red, Green, Blue, White, Amber)
                    buf.setChannel(u, start, r);
                    buf.setChannel(u, start + 1, g);
                    buf.setChannel(u, start + 2, b);
                    buf.setChannel(u, start + 3, 30);
                    buf.setChannel(u, start + 4, a);
                } else if (f.type().isMovingHead()) {
                    int pan = (int) (128 + 90 * Math.sin(demoTick + i * 0.8));
                    int tilt = (int) (128 + 60 * Math.cos(demoTick * 1.5 + i * 0.4));
                    buf.setChannel(u, start, pan);
                    buf.setChannel(u, start + 1, 0);
                    buf.setChannel(u, start + 2, tilt);
                    buf.setChannel(u, start + 3, 0);
                    buf.setChannel(u, start + 4, 0);
                    buf.setChannel(u, start + 5, 255); // Dimmer
                    buf.setChannel(u, start + 6, 0);   // Strobe
                    buf.setChannel(u, start + 7, r);
                    buf.setChannel(u, start + 8, g);
                    buf.setChannel(u, start + 9, b);
                    buf.setChannel(u, start + 10, 0);
                } else {
                    buf.setChannel(u, start, r);
                    buf.setChannel(u, start + 1, g);
                    buf.setChannel(u, start + 2, b);
                }
            }
        }
    }
}
