package de.exit.artnet2view.service;

import de.exit.artnet2view.core.model.Fixture;
import de.exit.artnet2view.core.model.RigProject;
import de.exit.artnet2view.core.model.Transform3D;
import de.exit.artnet2view.core.model.TrussElement;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Service orchestrating the active lighting project, entity selection, and persistence.
 */
public class RigService {

    private static final Logger log = LoggerFactory.getLogger(RigService.class);

    private final RigRepository repository;
    private final ObjectProperty<RigProject> activeProjectProperty = new SimpleObjectProperty<>();
    private final ObjectProperty<Fixture> selectedFixtureProperty = new SimpleObjectProperty<>(null);
    private final ObjectProperty<TrussElement> selectedTrussProperty = new SimpleObjectProperty<>(null);

    private Fixture copiedFixture = null;
    private TrussElement copiedTruss = null;

    public RigService(RigRepository repository) {
        this.repository = repository;
        this.activeProjectProperty.set(new RigProject("Default Stage"));
    }

    public RigProject getActiveProject() {
        return activeProjectProperty.get();
    }

    public ObjectProperty<RigProject> activeProjectProperty() {
        return activeProjectProperty;
    }

    public void setActiveProject(RigProject project) {
        clearSelection();
        activeProjectProperty.set(project != null ? project : new RigProject("Default Stage"));
    }

    public void createNewProject(String name) {
        clearSelection();
        activeProjectProperty.set(new RigProject(name));
    }

    public void saveActiveProject() {
        RigProject project = activeProjectProperty.get();
        if (project != null && repository != null) {
            RigProject saved = repository.save(project);
            activeProjectProperty.set(saved);
            log.info("Saved project '{}' with ID {}", saved.getName(), saved.getId());
        }
    }

    public boolean loadProject(Long id) {
        if (repository == null) {
            return false;
        }
        Optional<RigProject> loaded = repository.findById(id);
        if (loaded.isPresent()) {
            clearSelection();
            activeProjectProperty.set(loaded.get());
            log.info("Loaded project '{}' (ID {})", loaded.get().getName(), id);
            return true;
        }
        return false;
    }

    public List<RigProject> listProjects() {
        return repository != null ? repository.findAll() : List.of();
    }

    public void addFixture(Fixture fixture) {
        if (fixture != null) {
            getActiveProject().addFixture(fixture);
            setSelectedFixture(fixture);
        }
    }

    public void updateFixture(Fixture oldFixture, Fixture updatedFixture) {
        if (oldFixture == null || updatedFixture == null) {
            return;
        }
        getActiveProject().removeFixture(oldFixture.id());
        getActiveProject().addFixture(updatedFixture);
        if (selectedFixtureProperty.get() != null && selectedFixtureProperty.get().equals(oldFixture)) {
            selectedFixtureProperty.set(updatedFixture);
        }
    }

    public void removeFixture(Long id) {
        if (id != null) {
            getActiveProject().removeFixture(id);
            if (selectedFixtureProperty.get() != null && id.equals(selectedFixtureProperty.get().id())) {
                selectedFixtureProperty.set(null);
            }
        }
    }

    public void addTruss(TrussElement truss) {
        if (truss != null) {
            getActiveProject().addTruss(truss);
            setSelectedTruss(truss);
        }
    }

    public void updateTruss(TrussElement oldTruss, TrussElement updatedTruss) {
        if (oldTruss == null || updatedTruss == null) {
            return;
        }
        getActiveProject().removeTruss(oldTruss.id());
        getActiveProject().addTruss(updatedTruss);
        if (selectedTrussProperty.get() != null && selectedTrussProperty.get().equals(oldTruss)) {
            selectedTrussProperty.set(updatedTruss);
        }
    }

    public void removeTruss(Long id) {
        if (id != null) {
            getActiveProject().removeTruss(id);
            if (selectedTrussProperty.get() != null && id.equals(selectedTrussProperty.get().id())) {
                selectedTrussProperty.set(null);
            }
        }
    }

    public void clearSelection() {
        selectedFixtureProperty.set(null);
        selectedTrussProperty.set(null);
    }

    /**
     * Deletes the currently selected fixture or truss element from the rig.
     *
     * @return true if an element was selected and removed, false otherwise
     */
    public boolean deleteSelection() {
        Fixture selectedFix = getSelectedFixture();
        if (selectedFix != null) {
            removeFixture(selectedFix.id());
            return true;
        }
        TrussElement selectedTruss = getSelectedTruss();
        if (selectedTruss != null) {
            removeTruss(selectedTruss.id());
            return true;
        }
        return false;
    }

    public Fixture getSelectedFixture() {
        return selectedFixtureProperty.get();
    }

    public void setSelectedFixture(Fixture fixture) {
        selectedTrussProperty.set(null);
        selectedFixtureProperty.set(fixture);
    }

    public ObjectProperty<Fixture> selectedFixtureProperty() {
        return selectedFixtureProperty;
    }

    public TrussElement getSelectedTruss() {
        return selectedTrussProperty.get();
    }

    public void setSelectedTruss(TrussElement truss) {
        selectedFixtureProperty.set(null);
        selectedTrussProperty.set(truss);
    }

    public ObjectProperty<TrussElement> selectedTrussProperty() {
        return selectedTrussProperty;
    }

    /**
     * Copies the currently selected entity (Fixture or TrussElement) into the internal clipboard.
     */
    public void copySelection() {
        if (selectedFixtureProperty.get() != null) {
            this.copiedFixture = selectedFixtureProperty.get();
            this.copiedTruss = null;
            log.info("Copied fixture: {}", copiedFixture.name());
        } else if (selectedTrussProperty.get() != null) {
            this.copiedTruss = selectedTrussProperty.get();
            this.copiedFixture = null;
            log.info("Copied truss: {}", copiedTruss.id());
        }
    }

    /**
     * Checks if a fixture or truss is currently stored in the clipboard.
     */
    public boolean hasCopiedItem() {
        return copiedFixture != null || copiedTruss != null;
    }

    public Fixture getCopiedFixture() {
        return copiedFixture;
    }

    public TrussElement getCopiedTruss() {
        return copiedTruss;
    }

    /**
     * Pastes the copied entity into the active project.
     * Places the pasted entity at the transform of the currently selected element (or copied transform if none).
     * Automatically assigns a new entity ID and selects the pasted element.
     *
     * @param idGenerator supplier for unique entity IDs
     * @return {@code true} if an element was pasted, {@code false} otherwise
     */
    public boolean pasteSelection(Supplier<Long> idGenerator) {
        if (!hasCopiedItem() || idGenerator == null) {
            return false;
        }

        Transform3D targetTransform = getTargetTransform();
        long newId = idGenerator.get();

        if (copiedFixture != null) {
            int nextChannel = findNextFreeChannel(copiedFixture.universe(), copiedFixture.channelCount());
            String newName = copiedFixture.name() + " (Copy)";

            Fixture newFix = new Fixture(
                    newId,
                    newName,
                    copiedFixture.type(),
                    copiedFixture.universe(),
                    nextChannel,
                    copiedFixture.channelCount(),
                    targetTransform,
                    copiedFixture.panInvert(),
                    copiedFixture.tiltInvert(),
                    copiedFixture.beamAngle(),
                    copiedFixture.dmxMode()
            );

            addFixture(newFix);
            log.info("Pasted fixture '{}' (ID {}) at {}", newName, newId, targetTransform);
            return true;

        } else if (copiedTruss != null) {
            TrussElement newTruss = new TrussElement(
                    newId,
                    copiedTruss.type(),
                    targetTransform
            );

            addTruss(newTruss);
            log.info("Pasted truss (ID {}) at {}", newId, targetTransform);
            return true;
        }

        return false;
    }

    private Transform3D getTargetTransform() {
        if (selectedFixtureProperty.get() != null) {
            return selectedFixtureProperty.get().transform();
        }
        if (selectedTrussProperty.get() != null) {
            return selectedTrussProperty.get().transform();
        }
        if (copiedFixture != null) {
            return copiedFixture.transform();
        }
        if (copiedTruss != null) {
            return copiedTruss.transform();
        }
        return Transform3D.ZERO;
    }

    /**
     * Finds the lowest available contiguous DMX channel block within the specified universe.
     *
     * @param universe     Art-Net universe index (0 - 15)
     * @param channelCount consecutive channels required
     * @return 1-based start channel (1 - 512), or 1 as fallback
     */
    public int findNextFreeChannel(int universe, int channelCount) {
        RigProject project = getActiveProject();
        if (project == null || channelCount <= 0 || channelCount > 512) {
            return 1;
        }

        boolean[] used = new boolean[513];
        for (Fixture f : project.getFixtures()) {
            if (f.universe() == universe) {
                int start = f.startChannel();
                int end = f.endChannel();
                for (int ch = start; ch <= end && ch <= 512; ch++) {
                    used[ch] = true;
                }
            }
        }

        for (int ch = 1; ch <= 512 - channelCount + 1; ch++) {
            boolean fits = true;
            for (int k = 0; k < channelCount; k++) {
                if (used[ch + k]) {
                    fits = false;
                    break;
                }
            }
            if (fits) {
                return ch;
            }
        }
        return 1;
    }
}
