package de.exit.artnet2view.service;

import de.exit.artnet2view.core.model.Fixture;
import de.exit.artnet2view.core.model.RigProject;
import de.exit.artnet2view.core.model.Transform3D;
import de.exit.artnet2view.core.model.TrussElement;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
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
    private final ObservableList<Fixture> selectedFixtures = FXCollections.observableArrayList();
    private final ObservableList<Fixture> unmodifiableSelectedFixtures = FXCollections.unmodifiableObservableList(selectedFixtures);

    private Fixture copiedFixture = null;
    private final List<Fixture> copiedFixtures = new ArrayList<>();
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
        for (int i = 0; i < selectedFixtures.size(); i++) {
            if (Objects.equals(selectedFixtures.get(i).id(), oldFixture.id())) {
                selectedFixtures.set(i, updatedFixture);
            }
        }
        if (selectedFixtureProperty.get() != null && Objects.equals(selectedFixtureProperty.get().id(), oldFixture.id())) {
            selectedFixtureProperty.set(updatedFixture);
        }
    }

    public void removeFixture(Long id) {
        if (id != null) {
            getActiveProject().removeFixture(id);
            selectedFixtures.removeIf(f -> Objects.equals(f.id(), id));
            if (selectedFixtureProperty.get() != null && id.equals(selectedFixtureProperty.get().id())) {
                selectedFixtureProperty.set(selectedFixtures.isEmpty() ? null : selectedFixtures.get(selectedFixtures.size() - 1));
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
        selectedFixtures.clear();
        selectedFixtureProperty.set(null);
        selectedTrussProperty.set(null);
    }

    /**
     * Deletes all currently selected fixtures or selected truss element from the rig.
     *
     * @return true if an element was selected and removed, false otherwise
     */
    public boolean deleteSelection() {
        if (!selectedFixtures.isEmpty()) {
            List<Fixture> toDelete = new ArrayList<>(selectedFixtures);
            selectedFixtures.clear();
            selectedFixtureProperty.set(null);
            for (Fixture f : toDelete) {
                getActiveProject().removeFixture(f.id());
            }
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
        selectedFixtures.clear();
        if (fixture != null) {
            selectedFixtures.add(fixture);
            selectedFixtureProperty.set(fixture);
        } else {
            selectedFixtureProperty.set(null);
        }
    }

    public ObservableList<Fixture> getSelectedFixtures() {
        return unmodifiableSelectedFixtures;
    }

    public ObservableList<Fixture> selectedFixturesProperty() {
        return selectedFixtures;
    }

    public void setSelectedFixtures(List<Fixture> fixtures) {
        selectedTrussProperty.set(null);
        selectedFixtures.clear();
        if (fixtures != null) {
            for (Fixture f : fixtures) {
                if (f != null && selectedFixtures.stream().noneMatch(existing -> Objects.equals(existing.id(), f.id()))) {
                    selectedFixtures.add(f);
                }
            }
        }
        selectedFixtureProperty.set(selectedFixtures.isEmpty() ? null : selectedFixtures.get(selectedFixtures.size() - 1));
    }

    public void toggleFixtureSelection(Fixture fixture) {
        if (fixture == null) {
            return;
        }
        selectedTrussProperty.set(null);
        boolean removed = selectedFixtures.removeIf(f -> Objects.equals(f.id(), fixture.id()));
        if (!removed) {
            selectedFixtures.add(fixture);
        }
        selectedFixtureProperty.set(selectedFixtures.isEmpty() ? null : selectedFixtures.get(selectedFixtures.size() - 1));
    }

    /**
     * Translates all currently selected fixtures by a relative 3D delta.
     *
     * @param deltaX delta along the X axis
     * @param deltaY delta along the Y axis
     * @param deltaZ delta along the Z axis
     */
    public void translateSelectedFixtures(double deltaX, double deltaY, double deltaZ) {
        if (selectedFixtures.isEmpty() || (deltaX == 0.0 && deltaY == 0.0 && deltaZ == 0.0)) {
            return;
        }
        List<Fixture> toUpdate = List.copyOf(selectedFixtures);
        for (Fixture f : toUpdate) {
            Transform3D t = f.transform();
            Transform3D newTransform = t.withPosition(t.x() + deltaX, t.y() + deltaY, t.z() + deltaZ);
            updateFixture(f, f.withTransform(newTransform));
        }
    }

    /**
     * Sets the orientation (pitch, yaw, roll) synchronously on all currently selected fixtures.
     *
     * @param pitch pitch angle in degrees
     * @param yaw   yaw (pan) angle in degrees
     * @param roll  roll angle in degrees
     */
    public void setSelectedFixturesRotation(double pitch, double yaw, double roll) {
        if (selectedFixtures.isEmpty()) {
            return;
        }
        List<Fixture> toUpdate = List.copyOf(selectedFixtures);
        for (Fixture f : toUpdate) {
            Transform3D newTransform = f.transform().withRotation(pitch, yaw, roll);
            updateFixture(f, f.withTransform(newTransform));
        }
    }

    /**
     * Sets the DMX universe for all currently selected fixtures.
     *
     * @param universe target DMX universe (0-15)
     */
    public void setSelectedFixturesUniverse(int universe) {
        if (selectedFixtures.isEmpty()) {
            return;
        }
        List<Fixture> toUpdate = List.copyOf(selectedFixtures);
        for (Fixture f : toUpdate) {
            Fixture updated = new Fixture(
                    f.id(), f.name(), f.type(), universe,
                    f.startChannel(), f.channelCount(), f.transform(),
                    f.panInvert(), f.tiltInvert(), f.beamAngle(),
                    f.dmxMode()
            );
            updateFixture(f, updated);
        }
    }

    /**
     * Updates pan and/or tilt inversion flags for all currently selected fixtures.
     * Pass {@code null} to preserve the current value for an axis.
     *
     * @param panInvert  new pan invert flag or null to keep unchanged
     * @param tiltInvert new tilt invert flag or null to keep unchanged
     */
    public void setSelectedFixturesInvert(Boolean panInvert, Boolean tiltInvert) {
        if (selectedFixtures.isEmpty()) {
            return;
        }
        List<Fixture> toUpdate = List.copyOf(selectedFixtures);
        for (Fixture f : toUpdate) {
            boolean pInv = panInvert != null ? panInvert : f.panInvert();
            boolean tInv = tiltInvert != null ? tiltInvert : f.tiltInvert();
            Fixture updated = new Fixture(
                    f.id(), f.name(), f.type(), f.universe(),
                    f.startChannel(), f.channelCount(), f.transform(),
                    pInv, tInv, f.beamAngle(),
                    f.dmxMode()
            );
            updateFixture(f, updated);
        }
    }

    public ObjectProperty<Fixture> selectedFixtureProperty() {
        return selectedFixtureProperty;
    }

    public TrussElement getSelectedTruss() {
        return selectedTrussProperty.get();
    }

    public void setSelectedTruss(TrussElement truss) {
        selectedFixtures.clear();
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
        copiedFixtures.clear();
        if (!selectedFixtures.isEmpty()) {
            this.copiedFixtures.addAll(selectedFixtures);
            this.copiedFixture = selectedFixtures.get(0);
            this.copiedTruss = null;
            log.info("Copied {} fixture(s)", copiedFixtures.size());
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
        return !copiedFixtures.isEmpty() || copiedTruss != null;
    }

    public Fixture getCopiedFixture() {
        return copiedFixture;
    }

    public List<Fixture> getCopiedFixtures() {
        return Collections.unmodifiableList(copiedFixtures);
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

        if (!copiedFixtures.isEmpty()) {
            Fixture refFixture = copiedFixtures.get(0);
            Transform3D refTransform = refFixture.transform();
            Transform3D targetTransform = getTargetTransform();

            double dx, dy, dz;
            if (selectedFixtureProperty.get() != null && !Objects.equals(selectedFixtureProperty.get().id(), refFixture.id())) {
                dx = targetTransform.x() - refTransform.x();
                dy = targetTransform.y() - refTransform.y();
                dz = targetTransform.z() - refTransform.z();
            } else if (selectedTrussProperty.get() != null) {
                dx = targetTransform.x() - refTransform.x();
                dy = targetTransform.y() - refTransform.y();
                dz = targetTransform.z() - refTransform.z();
            } else {
                dx = 1.0;
                dy = 0.0;
                dz = 0.0;
            }

            List<Fixture> pastedFixtures = new ArrayList<>();
            for (Fixture orig : copiedFixtures) {
                long newId = idGenerator.get();
                int nextChannel = findNextFreeChannel(orig.universe(), orig.channelCount());
                String newName = orig.name() + " (Copy)";

                Transform3D newTransform = new Transform3D(
                        orig.transform().x() + dx,
                        orig.transform().y() + dy,
                        orig.transform().z() + dz,
                        orig.transform().yaw(),
                        orig.transform().pitch(),
                        orig.transform().roll()
                );

                Fixture newFix = new Fixture(
                        newId,
                        newName,
                        orig.type(),
                        orig.universe(),
                        nextChannel,
                        orig.channelCount(),
                        newTransform,
                        orig.panInvert(),
                        orig.tiltInvert(),
                        orig.beamAngle(),
                        orig.dmxMode()
                );

                getActiveProject().addFixture(newFix);
                pastedFixtures.add(newFix);
            }

            setSelectedFixtures(pastedFixtures);
            log.info("Pasted {} fixture(s)", pastedFixtures.size());
            return true;

        } else if (copiedTruss != null) {
            long newId = idGenerator.get();
            Transform3D targetTransform = getTargetTransform();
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
