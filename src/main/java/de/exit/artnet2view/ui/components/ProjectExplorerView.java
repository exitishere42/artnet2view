package de.exit.artnet2view.ui.components;

import de.exit.artnet2view.core.model.Fixture;
import de.exit.artnet2view.core.model.FixtureType;
import de.exit.artnet2view.core.model.RigProject;
import de.exit.artnet2view.core.model.TrussElement;
import de.exit.artnet2view.service.RigService;
import de.exit.artnet2view.ui.theme.LucideIcon;
import javafx.application.Platform;
import javafx.collections.ListChangeListener;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Hierarchical Project Explorer tree view for ArtNet2View.
 * Groups fixtures into Moving Heads, PAR Lights, and Truss elements.
 * Clicking any element selects it in RigService and switches the dock to the Inspector.
 */
public class ProjectExplorerView extends VBox {

    public enum NodeType {
        FOLDER_MOVING_HEADS,
        FOLDER_PARS,
        FOLDER_TRUSSES,
        ITEM_MOVING_HEAD,
        ITEM_PAR,
        ITEM_TRUSS
    }

    public static class ExplorerNode {
        private final String id;
        private final String name;
        private final String subtitle;
        private final NodeType type;
        private final boolean folder;
        private final String iconName;
        private final String iconColor;
        private final Fixture fixture;
        private final TrussElement truss;

        public ExplorerNode(String id, String name, String subtitle, NodeType type, boolean folder,
                            String iconName, String iconColor, Fixture fixture, TrussElement truss) {
            this.id = id;
            this.name = name;
            this.subtitle = subtitle;
            this.type = type;
            this.folder = folder;
            this.iconName = iconName;
            this.iconColor = iconColor;
            this.fixture = fixture;
            this.truss = truss;
        }

        public String getId() { return id; }
        public String getName() { return name; }
        public String getSubtitle() { return subtitle; }
        public NodeType getType() { return type; }
        public boolean isFolder() { return folder; }
        public String getIconName() { return iconName; }
        public String getIconColor() { return iconColor; }
        public Fixture getFixture() { return fixture; }
        public TrussElement getTruss() { return truss; }

        @Override
        public String toString() {
            return name;
        }
    }

    private final RigService rigService;
    private final Runnable onSelectionChanged;
    private final Runnable onStageModified;
    private final Runnable onPasteRequested;

    private final TreeView<ExplorerNode> treeView;
    private final TreeItem<ExplorerNode> rootItem;
    private boolean suppressSelectionEvent = false;

    public ProjectExplorerView(RigService rigService, Runnable onSelectionChanged, Runnable onStageModified) {
        this(rigService, onSelectionChanged, onStageModified, null);
    }

    public ProjectExplorerView(RigService rigService, Runnable onSelectionChanged, Runnable onStageModified, Runnable onPasteRequested) {
        this.rigService = Objects.requireNonNull(rigService, "rigService must not be null");
        this.onSelectionChanged = onSelectionChanged;
        this.onStageModified = onStageModified;
        this.onPasteRequested = onPasteRequested;

        getStyleClass().add("project-explorer-view");
        VBox.setVgrow(this, Priority.ALWAYS);

        ExplorerNode rootObj = new ExplorerNode("root", "Project", "", null, true, "box", "#FFFFFF", null, null);
        this.rootItem = new TreeItem<>(rootObj);
        rootItem.setExpanded(true);

        this.treeView = new TreeView<>(rootItem);
        treeView.setShowRoot(false);
        treeView.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        treeView.getStyleClass().add("project-explorer-tree");
        VBox.setVgrow(treeView, Priority.ALWAYS);

        treeView.setCellFactory(tv -> new ExplorerTreeCell());
        treeView.setContextMenu(buildContextMenu());

        treeView.getSelectionModel().getSelectedItems().addListener((ListChangeListener<TreeItem<ExplorerNode>>) c -> {
            if (suppressSelectionEvent) {
                return;
            }
            List<Fixture> selectedFixtures = new ArrayList<>();
            TrussElement selectedTruss = null;

            for (TreeItem<ExplorerNode> item : treeView.getSelectionModel().getSelectedItems()) {
                if (item != null && item.getValue() != null && !item.getValue().isFolder()) {
                    if (item.getValue().getFixture() != null) {
                        selectedFixtures.add(item.getValue().getFixture());
                    } else if (item.getValue().getTruss() != null) {
                        selectedTruss = item.getValue().getTruss();
                    }
                }
            }

            if (!selectedFixtures.isEmpty()) {
                rigService.setSelectedFixtures(selectedFixtures);
                if (this.onSelectionChanged != null) {
                    this.onSelectionChanged.run();
                }
            } else if (selectedTruss != null) {
                rigService.setSelectedTruss(selectedTruss);
                if (this.onSelectionChanged != null) {
                    this.onSelectionChanged.run();
                }
            }
        });

        getChildren().add(treeView);

        rebuildTree();
    }

    /**
     * Rebuilds the TreeView to reflect current fixtures and trusses in the active RigProject.
     */
    public void rebuildTree() {
        if (!Platform.isFxApplicationThread()) {
            Platform.runLater(this::rebuildTree);
            return;
        }

        Map<String, Boolean> expandedState = new HashMap<>();
        for (TreeItem<ExplorerNode> child : rootItem.getChildren()) {
            if (child.getValue() != null && child.getValue().isFolder()) {
                expandedState.put(child.getValue().getId(), child.isExpanded());
            }
        }

        suppressSelectionEvent = true;
        try {
            rootItem.getChildren().clear();

            RigProject project = rigService.getActiveProject();
            if (project == null) {
                return;
            }

            // 1. Moving Heads Folder
            var movingHeads = project.getFixtures().stream()
                    .filter(f -> f.type() != null && f.type().isMovingHead())
                    .toList();
            String mhTitle = "Moving Heads (" + movingHeads.size() + ")";
            ExplorerNode mhFolderNode = new ExplorerNode("folder_mh", mhTitle, "",
                    NodeType.FOLDER_MOVING_HEADS, true, LucideIcon.BOX, "#38BDF8", null, null);
            TreeItem<ExplorerNode> mhFolderItem = new TreeItem<>(mhFolderNode);
            mhFolderItem.setExpanded(expandedState.getOrDefault("folder_mh", true));

            for (Fixture fix : movingHeads) {
                String sub = "Ch. " + fix.startChannel() + "-" + (fix.startChannel() + fix.channelCount() - 1) + " • U" + fix.universe();
                ExplorerNode fixNode = new ExplorerNode("fix_" + fix.id(), fix.name(), sub,
                        NodeType.ITEM_MOVING_HEAD, false, LucideIcon.BOX, "#38BDF8", fix, null);
                mhFolderItem.getChildren().add(new TreeItem<>(fixNode));
            }

            // 2. PAR & LED Lights Folder (all non-moving-head fixtures)
            var pars = project.getFixtures().stream()
                    .filter(f -> f.type() == null || !f.type().isMovingHead())
                    .toList();
            String parTitle = "PAR-Scheinwerfer & LED (" + pars.size() + ")";
            ExplorerNode parFolderNode = new ExplorerNode("folder_par", parTitle, "",
                    NodeType.FOLDER_PARS, true, LucideIcon.BOX, "#F59E0B", null, null);
            TreeItem<ExplorerNode> parFolderItem = new TreeItem<>(parFolderNode);
            parFolderItem.setExpanded(expandedState.getOrDefault("folder_par", true));

            for (Fixture fix : pars) {
                String sub = "Ch. " + fix.startChannel() + "-" + (fix.startChannel() + fix.channelCount() - 1) + " • U" + fix.universe();
                ExplorerNode fixNode = new ExplorerNode("fix_" + fix.id(), fix.name(), sub,
                        NodeType.ITEM_PAR, false, LucideIcon.BOX, "#F59E0B", fix, null);
                parFolderItem.getChildren().add(new TreeItem<>(fixNode));
            }

            // 3. Trusses Folder
            var trusses = project.getTrusses();
            String trussTitle = "Traversen (" + trusses.size() + ")";
            ExplorerNode trussFolderNode = new ExplorerNode("folder_truss", trussTitle, "",
                    NodeType.FOLDER_TRUSSES, true, LucideIcon.LAYERS, "#A78BFA", null, null);
            TreeItem<ExplorerNode> trussFolderItem = new TreeItem<>(trussFolderNode);
            trussFolderItem.setExpanded(expandedState.getOrDefault("folder_truss", true));

            for (TrussElement truss : trusses) {
                String name = "Traverse #" + truss.id();
                String sub = "F34 (2.0m)";
                ExplorerNode tNode = new ExplorerNode("truss_" + truss.id(), name, sub,
                        NodeType.ITEM_TRUSS, false, LucideIcon.LAYERS, "#A78BFA", null, truss);
                trussFolderItem.getChildren().add(new TreeItem<>(tNode));
            }

            rootItem.getChildren().addAll(mhFolderItem, parFolderItem, trussFolderItem);

            syncActiveSelection();
        } finally {
            suppressSelectionEvent = false;
        }
    }

    public void syncActiveSelection() {
        if (!Platform.isFxApplicationThread()) {
            Platform.runLater(this::syncActiveSelection);
            return;
        }
        suppressSelectionEvent = true;
        try {
            treeView.getSelectionModel().clearSelection();
            List<Fixture> selFixtures = rigService.getSelectedFixtures();
            TrussElement selTruss = rigService.getSelectedTruss();

            if (selFixtures.isEmpty() && selTruss == null) {
                return;
            }

            Set<Long> fixIds = new HashSet<>();
            for (Fixture f : selFixtures) {
                if (f != null && f.id() != null) {
                    fixIds.add(f.id());
                }
            }

            for (TreeItem<ExplorerNode> folder : rootItem.getChildren()) {
                for (TreeItem<ExplorerNode> item : folder.getChildren()) {
                    ExplorerNode val = item.getValue();
                    if (val != null) {
                        if (!fixIds.isEmpty() && val.getFixture() != null && fixIds.contains(val.getFixture().id())) {
                            treeView.getSelectionModel().select(item);
                        } else if (selTruss != null && val.getTruss() != null && Objects.equals(val.getTruss().id(), selTruss.id())) {
                            treeView.getSelectionModel().select(item);
                        }
                    }
                }
            }
        } finally {
            suppressSelectionEvent = false;
        }
    }

    private class ExplorerTreeCell extends TreeCell<ExplorerNode> {

        private final HBox layout = new HBox(8);
        private final Label lblTitle = new Label();
        private final Label lblSubtitle = new Label();
        private final Region spacer = new Region();
        private final HBox graphicContainer = new HBox();

        ExplorerTreeCell() {
            layout.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(spacer, Priority.ALWAYS);

            lblTitle.setStyle("-fx-text-fill: #E5E7EB; -fx-font-size: 12px;");
            lblSubtitle.setStyle("-fx-text-fill: #9CA3AF; -fx-font-size: 11px;");

            layout.getChildren().addAll(graphicContainer, lblTitle, spacer, lblSubtitle);
        }

        @Override
        protected void updateItem(ExplorerNode item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setGraphic(null);
                setContextMenu(null);
                return;
            }

            graphicContainer.getChildren().clear();
            Node icon = LucideIcon.create(item.getIconName(), item.isFolder() ? 15 : 14, item.getIconColor());
            graphicContainer.getChildren().add(icon);

            lblTitle.setText(item.getName());
            if (item.isFolder()) {
                lblTitle.setStyle("-fx-text-fill: #F3F4F6; -fx-font-size: 12px; -fx-font-weight: bold;");
                lblSubtitle.setText("");
                setContextMenu(null);
            } else {
                lblTitle.setStyle("-fx-text-fill: #E5E7EB; -fx-font-size: 12px; -fx-font-weight: 500;");
                lblSubtitle.setText(item.getSubtitle());

                // Context Menu for Items (Delete / Duplicate)
                ContextMenu cm = new ContextMenu();
                MenuItem miDelete = new MenuItem("Löschen");
                miDelete.setOnAction(e -> {
                    if (item.getFixture() != null) {
                        rigService.removeFixture(item.getFixture().id());
                    } else if (item.getTruss() != null) {
                        rigService.removeTruss(item.getTruss().id());
                    }
                    if (onStageModified != null) {
                        onStageModified.run();
                    }
                    rebuildTree();
                });
                cm.getItems().add(miDelete);
                setContextMenu(cm);
            }

            setGraphic(layout);
        }
    }

    /**
     * Returns the underlying TreeView instance.
     *
     * @return the explorer TreeView
     */
    public TreeView<ExplorerNode> getTreeView() {
        return treeView;
    }

    private ContextMenu buildContextMenu() {
        ContextMenu cm = new ContextMenu();

        MenuItem miCopy = new MenuItem("Kopieren");
        miCopy.setOnAction(e -> rigService.copySelection());

        MenuItem miPaste = new MenuItem("Einfügen");
        miPaste.setOnAction(e -> {
            if (onPasteRequested != null) {
                onPasteRequested.run();
            }
        });

        MenuItem miDelete = new MenuItem("Löschen");
        miDelete.setOnAction(e -> {
            if (!rigService.getSelectedFixtures().isEmpty() || rigService.getSelectedTruss() != null) {
                rigService.deleteSelection();
                if (onStageModified != null) {
                    onStageModified.run();
                }
                rebuildTree();
            }
        });

        cm.getItems().addAll(miCopy, miPaste, new SeparatorMenuItem(), miDelete);
        return cm;
    }
}
