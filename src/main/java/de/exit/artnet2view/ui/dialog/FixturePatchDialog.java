package de.exit.artnet2view.ui.dialog;

import de.exit.artnet2view.core.fixture.DmxMode;
import de.exit.artnet2view.core.fixture.FixtureDefinition;
import de.exit.artnet2view.core.model.Fixture;
import de.exit.artnet2view.core.model.FixtureType;
import de.exit.artnet2view.core.model.Transform3D;
import de.exit.artnet2view.service.FixtureLibraryService;
import de.exit.artnet2view.service.RigService;
import de.exit.artnet2view.ui.theme.LucideIcon;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;

import java.io.File;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * In-App Modal Dialog for importing and patching lighting fixtures (QLC+ .qxf & GDTF .gdtf).
 * Visually and functionally 1:1 identical to JDMX FixturePatchDialog.
 */
public class FixturePatchDialog {

    private static final Logger LOGGER = Logger.getLogger(FixturePatchDialog.class.getName());

    private final Consumer<Node> showOverlay;
    private final Runnable hideOverlay;
    private final FixtureLibraryService libraryService;
    private final RigService rigService;
    private final Runnable onStageModified;
    private final Supplier<Long> idGenerator;

    private final VBox card;

    private TextField searchField;
    private ComboBox<String> comboManufacturer;
    private ComboBox<FixtureDefinition> comboModel;
    private ComboBox<DmxMode> comboMode;

    private Spinner<Integer> spinnerUniverse;
    private Spinner<Integer> spinnerAddress;
    private Spinner<Integer> spinnerQuantity;

    private Button btnImportFile;
    private Button btnClose;
    private Button btnCancel;
    private Button btnPatch;

    /**
     * Shows the Fixture Patch Dialog inside an overlay container.
     */
    public static void show(Consumer<Node> showOverlay,
                            Runnable hideOverlay,
                            FixtureLibraryService libraryService,
                            RigService rigService,
                            Runnable onStageModified,
                            Supplier<Long> idGenerator) {
        FixturePatchDialog dialog = new FixturePatchDialog(showOverlay, hideOverlay, libraryService, rigService, onStageModified, idGenerator);
        showOverlay.accept(dialog.getView());
    }

    public FixturePatchDialog(Consumer<Node> showOverlay,
                              Runnable hideOverlay,
                              FixtureLibraryService libraryService,
                              RigService rigService,
                              Runnable onStageModified,
                              Supplier<Long> idGenerator) {
        this.showOverlay = Objects.requireNonNull(showOverlay, "showOverlay must not be null");
        this.hideOverlay = Objects.requireNonNull(hideOverlay, "hideOverlay must not be null");
        this.libraryService = Objects.requireNonNull(libraryService, "libraryService must not be null");
        this.rigService = Objects.requireNonNull(rigService, "rigService must not be null");
        this.onStageModified = onStageModified;
        this.idGenerator = idGenerator != null ? idGenerator : System::currentTimeMillis;

        this.card = new VBox(12);
        card.getStyleClass().add("settings-dialog-card");
        card.setMinWidth(480);
        card.setPrefWidth(520);
        card.setMaxWidth(540);
        card.setMaxHeight(Region.USE_PREF_SIZE);

        buildUi();
    }

    private void buildUi() {
        // 1. Header
        HBox header = buildHeader();

        // 2. Form Grid
        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(12);
        grid.setPadding(new Insets(10, 0, 10, 0));

        // Search Field & Import Button row
        this.searchField = new TextField();
        searchField.setPromptText("Hersteller oder Modell suchen...");
        searchField.getStyleClass().add("settings-search-field");
        searchField.textProperty().addListener((obs, oldVal, newVal) -> onSearchChanged(newVal));
        HBox.setHgrow(searchField, Priority.ALWAYS);

        LucideIcon searchIcon = new LucideIcon("search", 14, Color.web("#9CA3AF"));
        HBox searchBox = new HBox(6, searchIcon, searchField);
        searchBox.setAlignment(Pos.CENTER_LEFT);
        searchBox.getStyleClass().add("settings-search-box");
        HBox.setHgrow(searchBox, Priority.ALWAYS);

        this.btnImportFile = new Button("Datei importieren...");
        btnImportFile.getStyleClass().add("settings-btn-secondary");
        btnImportFile.setGraphic(new LucideIcon("folder-open", 14, Color.web("#38BDF8")));
        btnImportFile.setOnAction(e -> onImportFileClicked());

        HBox searchRow = new HBox(8, searchBox, btnImportFile);
        searchRow.setAlignment(Pos.CENTER_LEFT);
        grid.add(searchRow, 0, 0, 2, 1);

        // Manufacturer with Tag icon
        HBox lblMfgBox = createFieldLabel("Hersteller:", "tag", Color.web("#38BDF8"));
        this.comboManufacturer = new ComboBox<>();
        comboManufacturer.getStyleClass().add("settings-combo");
        comboManufacturer.setMaxWidth(Double.MAX_VALUE);
        comboManufacturer.getItems().setAll(libraryService.getManufacturers());
        comboManufacturer.valueProperty().addListener((obs, oldV, newV) -> onManufacturerSelected(newV));
        grid.add(lblMfgBox, 0, 1);
        grid.add(comboManufacturer, 1, 1);

        // Model with Box icon
        HBox lblModelBox = createFieldLabel("Modell:", "box", Color.web("#FEDC94"));
        this.comboModel = new ComboBox<>();
        comboModel.getStyleClass().add("settings-combo");
        comboModel.setMaxWidth(Double.MAX_VALUE);
        comboModel.valueProperty().addListener((obs, oldV, newV) -> onModelSelected(newV));
        grid.add(lblModelBox, 0, 2);
        grid.add(comboModel, 1, 2);

        // DMX Mode with Sliders icon
        HBox lblModeBox = createFieldLabel("DMX-Modus:", "sliders", Color.web("#F59E0B"));
        this.comboMode = new ComboBox<>();
        comboMode.getStyleClass().add("settings-combo");
        comboMode.setMaxWidth(Double.MAX_VALUE);
        grid.add(lblModeBox, 0, 3);
        grid.add(comboMode, 1, 3);

        // Universe & Start Address with Cable icon
        HBox lblAddrBox = createFieldLabel("Startadresse:", "cable", Color.web("#2DD4BF"));

        this.spinnerUniverse = new Spinner<>(1, 16, 1);
        spinnerUniverse.setEditable(true);
        spinnerUniverse.setPrefWidth(85);

        this.spinnerAddress = new Spinner<>(1, 512, 1);
        spinnerAddress.setEditable(true);
        spinnerAddress.setPrefWidth(95);

        Label lblU = new Label("U:");
        lblU.getStyleClass().add("settings-sublabel");
        Label lblA = new Label("Adr:");
        lblA.getStyleClass().add("settings-sublabel");

        HBox addrBox = new HBox(8, lblU, spinnerUniverse, lblA, spinnerAddress);
        addrBox.setAlignment(Pos.CENTER_LEFT);
        grid.add(lblAddrBox, 0, 4);
        grid.add(addrBox, 1, 4);

        // Quantity with Layers icon
        HBox lblQtyBox = createFieldLabel("Anzahl:", "layers", Color.web("#10B981"));
        this.spinnerQuantity = new Spinner<>(1, 32, 1);
        spinnerQuantity.setEditable(true);
        spinnerQuantity.setPrefWidth(95);
        grid.add(lblQtyBox, 0, 5);
        grid.add(spinnerQuantity, 1, 5);

        // Select first manufacturer by default
        if (!comboManufacturer.getItems().isEmpty()) {
            comboManufacturer.getSelectionModel().selectFirst();
            onManufacturerSelected(comboManufacturer.getValue());
        }

        // 3. Footer
        HBox footer = buildFooter();

        card.getChildren().addAll(header, grid, footer);
    }

    private HBox createFieldLabel(String text, String iconName, Color color) {
        LucideIcon icon = new LucideIcon(iconName, 14, color);
        Label label = new Label(text);
        label.getStyleClass().add("settings-label");
        HBox box = new HBox(6, icon, label);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setMinWidth(115);
        return box;
    }

    private HBox buildHeader() {
        HBox header = new HBox(8);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("settings-dialog-header");

        LucideIcon icon = new LucideIcon("plus", 18, Color.web("#38BDF8"));
        Label title = new Label("Gerät patchen");
        title.getStyleClass().add("settings-dialog-title");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        this.btnClose = new Button();
        btnClose.getStyleClass().add("dialog-close-button");
        btnClose.setGraphic(new LucideIcon("x", 15, Color.web("#EF4444")));
        btnClose.setCursor(javafx.scene.Cursor.HAND);
        btnClose.setOnAction(e -> close());

        header.getChildren().addAll(icon, title, spacer, btnClose);
        return header;
    }

    private HBox buildFooter() {
        HBox footer = new HBox(8);
        footer.setAlignment(Pos.CENTER_RIGHT);
        footer.getStyleClass().add("settings-dialog-footer");

        this.btnCancel = new Button("Abbrechen");
        btnCancel.getStyleClass().add("settings-btn-secondary");
        btnCancel.setOnAction(e -> close());

        this.btnPatch = new Button("Patchen");
        btnPatch.getStyleClass().add("settings-btn-primary");
        btnPatch.setGraphic(new LucideIcon("plus", 14, Color.WHITE));
        btnPatch.setOnAction(e -> executePatch());

        footer.getChildren().addAll(btnCancel, btnPatch);
        return footer;
    }

    private void onSearchChanged(String query) {
        if (query == null || query.isBlank()) {
            comboManufacturer.getItems().setAll(libraryService.getManufacturers());
            if (!comboManufacturer.getItems().isEmpty()) {
                comboManufacturer.getSelectionModel().selectFirst();
            }
        } else {
            List<FixtureDefinition> results = libraryService.search(query);
            comboModel.getItems().setAll(results);
            if (!results.isEmpty()) {
                comboModel.getSelectionModel().selectFirst();
            }
        }
    }

    private void onManufacturerSelected(String mfg) {
        if (mfg != null) {
            List<FixtureDefinition> models = libraryService.getByManufacturer(mfg);
            comboModel.getItems().setAll(models);
            if (!models.isEmpty()) {
                comboModel.getSelectionModel().selectFirst();
            }
        }
    }

    private void onModelSelected(FixtureDefinition def) {
        if (def != null) {
            comboMode.getItems().setAll(def.getModes());
            if (!def.getModes().isEmpty()) {
                comboMode.getSelectionModel().selectFirst();
            }
        } else {
            comboMode.getItems().clear();
        }
    }

    private void onImportFileClicked() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Scheinwerfer-Profil importieren");
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Unterstützte Profile (*.qxf, *.gdtf)", "*.qxf", "*.gdtf"),
                new FileChooser.ExtensionFilter("QLC+ Profile (*.qxf)", "*.qxf"),
                new FileChooser.ExtensionFilter("GDTF Profile (*.gdtf)", "*.gdtf")
        );

        String userHome = System.getProperty("user.home");
        if (userHome != null) {
            File qlcDir = new File(userHome, "Documents/QLC+ Saves/qxf");
            if (qlcDir.exists() && qlcDir.isDirectory()) {
                chooser.setInitialDirectory(qlcDir);
            }
        }

        File file = chooser.showOpenDialog(card.getScene() != null ? card.getScene().getWindow() : null);
        if (file != null) {
            try {
                FixtureDefinition imported = libraryService.importFixture(file);
                comboManufacturer.getItems().setAll(libraryService.getManufacturers());
                comboManufacturer.getSelectionModel().select(imported.getManufacturer());
                comboModel.getSelectionModel().select(imported);
            } catch (Exception ex) {
                LOGGER.log(Level.WARNING, "Fehler beim Importieren von " + file.getName(), ex);
            }
        }
    }

    private void executePatch() {
        FixtureDefinition def = comboModel.getValue();
        DmxMode mode = comboMode.getValue();
        if (def == null || mode == null) {
            return;
        }

        int universe = spinnerUniverse.getValue() - 1; // 0-based Art-Net universe (0-15)
        int startAddr = spinnerAddress.getValue();
        int quantity = spinnerQuantity.getValue();

        for (int i = 0; i < quantity; i++) {
            int currentAddr = startAddr + (i * mode.getChannelCount());
            if (currentAddr > 512) {
                break;
            }

            long id = idGenerator.get();
            String name = def.getModel() + " " + id;
            boolean isMoving = def.isMovingHead() || mode.hasPanTilt();
            FixtureType fixType = isMoving ? FixtureType.MOVING_HEAD_SPOT : FixtureType.LED_PAR;

            double startX = (quantity > 1) ? (-((quantity - 1) * 1.2) / 2.0 + (i * 1.2)) : 0.0;
            double startY = isMoving ? -3.5 : -0.2;
            double startZ = 0.0;
            Transform3D transform = new Transform3D(startX, startY, startZ, 0, 0, 0);

            Fixture fixture = new Fixture(
                    id,
                    name,
                    fixType,
                    universe,
                    currentAddr,
                    mode.getChannelCount(),
                    transform,
                    false,
                    false,
                    isMoving ? 15.0 : 25.0,
                    mode
            );

            rigService.addFixture(fixture);
        }

        if (onStageModified != null) {
            onStageModified.run();
        }

        close();
    }

    private void close() {
        if (hideOverlay != null) {
            hideOverlay.run();
        }
    }

    public Node getView() {
        return card;
    }

    public TextField getSearchField() {
        return searchField;
    }

    public ComboBox<String> getComboManufacturer() {
        return comboManufacturer;
    }

    public ComboBox<FixtureDefinition> getComboModel() {
        return comboModel;
    }

    public ComboBox<DmxMode> getComboMode() {
        return comboMode;
    }

    public Spinner<Integer> getSpinnerUniverse() {
        return spinnerUniverse;
    }

    public Spinner<Integer> getSpinnerAddress() {
        return spinnerAddress;
    }

    public Spinner<Integer> getSpinnerQuantity() {
        return spinnerQuantity;
    }

    public Button getBtnImportFile() {
        return btnImportFile;
    }

    public Button getBtnClose() {
        return btnClose;
    }

    public Button getBtnPatch() {
        return btnPatch;
    }
}
