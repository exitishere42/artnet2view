package de.exit.artnet2view.ui.canvas;

import de.exit.artnet2view.core.dmx.ChannelMapping;
import de.exit.artnet2view.core.fixture.ChannelType;
import de.exit.artnet2view.core.fixture.DmxMode;
import de.exit.artnet2view.core.model.Fixture;
import de.exit.artnet2view.core.model.FixtureType;
import de.exit.artnet2view.core.model.Transform3D;
import javafx.geometry.Point3D;
import javafx.scene.Group;
import javafx.scene.SpotLight;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.shape.Cylinder;
import javafx.scene.shape.Sphere;
import javafx.scene.transform.Rotate;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Interactive 3D scene-graph representation of a lighting fixture.
 * Optimized with shared housing materials, reduced primitive tessellation,
 * and strict DMX dirty-checking to avoid redundant scene-graph invalidation.
 * Supports both predefined fixture types and custom imported profiles via {@link DmxMode}.
 */
public class Fixture3DNode extends Group {

    private static final PhongMaterial HOUSING_MAT = new PhongMaterial(Color.web("#1E1E1E"));
    private static final PhongMaterial SELECTION_MAT = new PhongMaterial(Color.web("#00E676"));
    private static final Color LENS_OFF_COLOR = Color.web("#1A1A1A");

    static {
        HOUSING_MAT.setSpecularColor(Color.web("#424242"));
        SELECTION_MAT.setSpecularColor(Color.WHITE);
    }

    private Fixture fixture;
    private final Rotate yawRotate;
    private final Rotate pitchRotate;
    private final Rotate rollRotate;
    private final Rotate panRotate;
    private final Rotate tiltRotate;
    private final BeamNode beamNode;
    private final Cylinder lensNode;
    private final PhongMaterial lensMaterial;
    private final SpotLight spotLight;
    private boolean realSpotLightEnabled = true;

    private final Cylinder selectionRing;
    private final TransformGizmo3D transformGizmo;
    private boolean selected;
    private GizmoDragHandler gizmoDragHandler;

    public interface GizmoDragHandler {
        void onDragStarted(Fixture fixture);
        void onTransformUpdated(Fixture fixture, Transform3D newTransform);
        void onDragFinished(Fixture fixture);
    }

    // DMX dirty-check state
    private int lastPanCoarse = -1;
    private int lastPanFine = -1;
    private int lastTiltCoarse = -1;
    private int lastTiltFine = -1;
    private int lastDimmer = -1;
    private int lastStrobe = -1;
    private int lastR = -1;
    private int lastG = -1;
    private int lastB = -1;
    private int lastW = -1;
    private boolean lastPanInvert;
    private boolean lastTiltInvert;
    private boolean lastLensLit = false;

    public Fixture3DNode(Fixture fixture, Consumer<Fixture> onSelect) {
        this(fixture, onSelect != null ? (f, ev) -> onSelect.accept(f) : null, null);
    }

    public Fixture3DNode(Fixture fixture, Consumer<Fixture> onSelect, Consumer<Fixture> onTransformUpdated) {
        this(fixture, onSelect != null ? (f, ev) -> onSelect.accept(f) : null, onTransformUpdated);
    }

    public Fixture3DNode(Fixture fixture, BiConsumer<Fixture, MouseEvent> onSelect, Consumer<Fixture> onTransformUpdated) {
        this.fixture = fixture;
        this.lastPanInvert = fixture.panInvert();
        this.lastTiltInvert = fixture.tiltInvert();

        setTranslateX(fixture.transform().x());
        setTranslateY(fixture.transform().y());
        setTranslateZ(fixture.transform().z());

        this.yawRotate = new Rotate(fixture.transform().yaw(), Rotate.Y_AXIS);
        this.pitchRotate = new Rotate(fixture.transform().pitch(), Rotate.X_AXIS);
        this.rollRotate = new Rotate(fixture.transform().roll(), Rotate.Z_AXIS);
        getTransforms().addAll(yawRotate, pitchRotate, rollRotate);

        this.panRotate = new Rotate(0, Rotate.Y_AXIS);
        this.tiltRotate = new Rotate(0, Rotate.X_AXIS);

        this.beamNode = new BeamNode(fixture.beamAngle(), 0.06);
        this.lensMaterial = new PhongMaterial(LENS_OFF_COLOR);
        this.lensMaterial.setSpecularColor(Color.TRANSPARENT);

        this.lensNode = new Cylinder(0.08, 0.02, 12);
        this.lensNode.setMaterial(lensMaterial);

        this.spotLight = new SpotLight(Color.BLACK);
        this.spotLight.setDirection(new Point3D(0, 1, 0));
        this.spotLight.setOuterAngle(Math.max(2.0, fixture.beamAngle() / 2.0));
        this.spotLight.setInnerAngle(Math.max(1.0, fixture.beamAngle() / 4.0));
        this.spotLight.setFalloff(1.2);
        this.spotLight.setMaxRange(30.0);
        this.spotLight.setLinearAttenuation(0.04);
        this.spotLight.setLightOn(false);

        this.selectionRing = new Cylinder(0.24, 0.015, 16);
        this.selectionRing.setMaterial(SELECTION_MAT);
        this.selectionRing.setVisible(false);

        this.transformGizmo = new TransformGizmo3D(
                () -> {
                    if (gizmoDragHandler != null) {
                        gizmoDragHandler.onDragStarted(this.fixture);
                    }
                },
                newTransform -> {
                    this.fixture = this.fixture.withTransform(newTransform);
                    setTranslateX(newTransform.x());
                    setTranslateY(newTransform.y());
                    setTranslateZ(newTransform.z());
                    if (gizmoDragHandler != null) {
                        gizmoDragHandler.onTransformUpdated(this.fixture, newTransform);
                    } else if (onTransformUpdated != null) {
                        onTransformUpdated.accept(this.fixture);
                    }
                },
                () -> {
                    if (gizmoDragHandler != null) {
                        gizmoDragHandler.onDragFinished(this.fixture);
                    }
                }
        );
        this.transformGizmo.setTransform(fixture.transform());

        buildGeometry();

        if (onSelect != null) {
            setOnMouseClicked(e -> {
                if (e.getButton() == MouseButton.PRIMARY && e.isStillSincePress()) {
                    onSelect.accept(this.fixture, e);
                    e.consume();
                }
            });
        }
    }

    private void buildGeometry() {
        getChildren().addAll(selectionRing, transformGizmo);

        if (fixture.isMovingHead()) {
            Box base = new Box(0.32, 0.12, 0.32);
            base.setMaterial(HOUSING_MAT);
            base.setTranslateY(0.06);

            Group yokeGroup = new Group();
            yokeGroup.setTranslateY(0.12);
            yokeGroup.getTransforms().add(panRotate);

            Box yokeBottom = new Box(0.30, 0.06, 0.12);
            yokeBottom.setMaterial(HOUSING_MAT);
            yokeBottom.setTranslateY(0.03);

            Box yokeLeft = new Box(0.06, 0.26, 0.10);
            yokeLeft.setMaterial(HOUSING_MAT);
            yokeLeft.setTranslateX(-0.13);
            yokeLeft.setTranslateY(0.16);

            Box yokeRight = new Box(0.06, 0.26, 0.10);
            yokeRight.setMaterial(HOUSING_MAT);
            yokeRight.setTranslateX(0.13);
            yokeRight.setTranslateY(0.16);

            yokeGroup.getChildren().addAll(yokeBottom, yokeLeft, yokeRight);

            Group headGroup = new Group();
            headGroup.setTranslateY(0.24);
            headGroup.getTransforms().add(tiltRotate);

            Sphere headBody = new Sphere(0.13, 14);
            headBody.setMaterial(HOUSING_MAT);

            Cylinder snout = new Cylinder(0.10, 0.16, 12);
            snout.setMaterial(HOUSING_MAT);
            snout.setTranslateY(0.10);

            lensNode.setTranslateY(0.18);
            beamNode.setTranslateY(0.19);
            spotLight.setTranslateY(0.20);

            headGroup.getChildren().addAll(headBody, snout, lensNode, beamNode, spotLight);
            yokeGroup.getChildren().add(headGroup);

            getChildren().addAll(base, yokeGroup);

        } else if (fixture.type() == FixtureType.LED_PAR || (fixture.dmxMode() != null && !fixture.isMovingHead())) {
            Cylinder can = new Cylinder(0.12, 0.24, 12);
            can.setMaterial(HOUSING_MAT);
            can.setTranslateY(0.12);

            lensNode.setTranslateY(0.24);
            beamNode.setTranslateY(0.25);
            spotLight.setTranslateY(0.25);

            getChildren().addAll(can, lensNode, beamNode, spotLight);

        } else {
            Box bar = new Box(1.0, 0.08, 0.08);
            bar.setMaterial(HOUSING_MAT);
            bar.setTranslateY(0.04);

            lensNode.setTranslateY(0.08);
            beamNode.setTranslateY(0.09);
            spotLight.setTranslateY(0.09);

            getChildren().addAll(bar, lensNode, beamNode, spotLight);
        }

        updateBeamGeometry();
    }

    public BeamNode getBeamNode() {
        return beamNode;
    }

    public SpotLight getSpotLight() {
        return spotLight;
    }

    public boolean isRealSpotLightEnabled() {
        return realSpotLightEnabled;
    }

    public void setRealSpotLightEnabled(boolean enabled) {
        this.realSpotLightEnabled = enabled;
        if (!enabled && spotLight != null) {
            spotLight.setLightOn(false);
        } else {
            invalidateDmxCache();
        }
    }

    /**
     * Updates the volumetric light beam length and floor spot geometry to cleanly stop at the stage floor plane (Y = 0.0).
     */
    public void updateBeamGeometry() {
        if (beamNode != null) {
            beamNode.updateFloorGeometry(0.0, fixture.beamAngle());
        }
    }

    public void setSelected(boolean selected) {
        setSelected(selected, selected);
    }

    public void setSelected(boolean selected, boolean showGizmo) {
        this.selected = selected;
        selectionRing.setVisible(selected);
        transformGizmo.setVisible(selected && showGizmo);
        if (selected && showGizmo) {
            transformGizmo.setTransform(fixture.transform());
        }
    }

    public boolean isSelected() {
        return selected;
    }

    public void setGizmoDragHandler(GizmoDragHandler gizmoDragHandler) {
        this.gizmoDragHandler = gizmoDragHandler;
    }

    public void setFixture(Fixture fixture) {
        this.fixture = fixture;
        updateBeamGeometry();
    }

    public void updateTransform(Transform3D newTransform) {
        this.fixture = this.fixture.withTransform(newTransform);
        setTranslateX(newTransform.x());
        setTranslateY(newTransform.y());
        setTranslateZ(newTransform.z());
        yawRotate.setAngle(newTransform.yaw());
        pitchRotate.setAngle(newTransform.pitch());
        rollRotate.setAngle(newTransform.roll());
        transformGizmo.setTransform(newTransform);
        updateBeamGeometry();
    }

    /**
     * Updates fixture metadata and 3D transform in-place without rebuilding geometry.
     *
     * @param updated updated fixture state
     */
    public void setFixtureAndTransform(Fixture updated) {
        if (updated == null) {
            return;
        }
        if (updated.startChannel() != this.fixture.startChannel()
                || updated.universe() != this.fixture.universe()) {
            invalidateDmxCache();
        }
        this.fixture = updated;
        updateTransform(updated.transform());
    }

    private void invalidateDmxCache() {
        lastDimmer = -1;
        lastPanCoarse = -1;
        lastTiltCoarse = -1;
    }

    /**
     * Applies DMX channel values to this fixture only when channel values or strobe state changed.
     *
     * @param universeData 512-byte DMX universe array
     * @return {@code true} if the 3D scene graph was updated, {@code false} if skipped
     */
    public boolean applyDmx(byte[] universeData) {
        if (universeData == null) {
            return false;
        }

        int start = fixture.startChannel() - 1;
        if (start < 0 || start >= universeData.length) {
            return false;
        }

        if (fixture.dmxMode() != null) {
            return applyDynamicDmx(universeData, start);
        }

        if (fixture.type().isMovingHead()) {
            int panCoarse = (universeData[start] & 0xFF);
            int panFine = (start + 1 < universeData.length) ? (universeData[start + 1] & 0xFF) : 0;
            int tiltCoarse = (start + 2 < universeData.length) ? (universeData[start + 2] & 0xFF) : 128;
            int tiltFine = (start + 3 < universeData.length) ? (universeData[start + 3] & 0xFF) : 0;

            int dimmer = (start + 5 < universeData.length) ? (universeData[start + 5] & 0xFF) : 0;
            int strobe = (start + 6 < universeData.length) ? (universeData[start + 6] & 0xFF) : 0;

            int r = (start + 7 < universeData.length) ? (universeData[start + 7] & 0xFF) : 0;
            int g = (start + 8 < universeData.length) ? (universeData[start + 8] & 0xFF) : 0;
            int b = (start + 9 < universeData.length) ? (universeData[start + 9] & 0xFF) : 0;
            int w = (start + 10 < universeData.length) ? (universeData[start + 10] & 0xFF) : 0;

            boolean panInv = fixture.panInvert();
            boolean tiltInv = fixture.tiltInvert();
            boolean strobing = ChannelMapping.isStrobing(strobe) && dimmer > 0;

            boolean unchanged = panCoarse == lastPanCoarse && panFine == lastPanFine
                    && tiltCoarse == lastTiltCoarse && tiltFine == lastTiltFine
                    && dimmer == lastDimmer && strobe == lastStrobe
                    && r == lastR && g == lastG && b == lastB && w == lastW
                    && panInv == lastPanInvert && tiltInv == lastTiltInvert;

            if (unchanged && !strobing) {
                return false;
            }

            boolean sceneMutated = false;

            if (panCoarse != lastPanCoarse || panFine != lastPanFine || panInv != lastPanInvert) {
                panRotate.setAngle(ChannelMapping.calculatePanAngle(panCoarse, panFine, 540.0, panInv));
                lastPanCoarse = panCoarse;
                lastPanFine = panFine;
                lastPanInvert = panInv;
                sceneMutated = true;
            }
            if (tiltCoarse != lastTiltCoarse || tiltFine != lastTiltFine || tiltInv != lastTiltInvert) {
                tiltRotate.setAngle(ChannelMapping.calculateTiltAngle(tiltCoarse, tiltFine, 270.0, tiltInv));
                lastTiltCoarse = tiltCoarse;
                lastTiltFine = tiltFine;
                lastTiltInvert = tiltInv;
                sceneMutated = true;
            }
            if (sceneMutated) {
                updateBeamGeometry();
            }

            boolean appearanceChanged = dimmer != lastDimmer || strobe != lastStrobe
                    || r != lastR || g != lastG || b != lastB || w != lastW || strobing;

            if (appearanceChanged) {
                double wNorm = ChannelMapping.toNormalized(w);
                double rNorm = (r > 0 || g > 0 || b > 0 || w > 0) ? ChannelMapping.toNormalized(r) : 1.0;
                double gNorm = (r > 0 || g > 0 || b > 0 || w > 0) ? ChannelMapping.toNormalized(g) : 0.95;
                double bNorm = (r > 0 || g > 0 || b > 0 || w > 0) ? ChannelMapping.toNormalized(b) : 0.90;

                double dimNorm = ChannelMapping.toNormalized(dimmer);
                double strobeHz = strobing ? ChannelMapping.calculateStrobeHz(strobe) : 0.0;

                if (beamNode.update(dimNorm, rNorm, gNorm, bNorm, wNorm, strobing, strobeHz)) {
                    sceneMutated = true;
                }
                updateSpotLight(dimNorm, rNorm, gNorm, bNorm, wNorm, strobing, strobeHz);
                if (dimmer != lastDimmer || r != lastR || g != lastG || b != lastB || w != lastW) {
                    if (updateLens(dimNorm, rNorm, gNorm, bNorm, wNorm)) {
                        sceneMutated = true;
                    }
                }
                lastDimmer = dimmer;
                lastStrobe = strobe;
                lastR = r;
                lastG = g;
                lastB = b;
                lastW = w;
            }

            return sceneMutated;

        } else {
            int dimmer = (universeData[start] & 0xFF);
            int strobe = (start + 1 < universeData.length) ? (universeData[start + 1] & 0xFF) : 0;
            int r = (start + 2 < universeData.length) ? (universeData[start + 2] & 0xFF) : 0;
            int g = (start + 3 < universeData.length) ? (universeData[start + 3] & 0xFF) : 0;
            int b = (start + 4 < universeData.length) ? (universeData[start + 4] & 0xFF) : 0;
            int w = (start + 5 < universeData.length) ? (universeData[start + 5] & 0xFF) : 0;

            boolean strobing = ChannelMapping.isStrobing(strobe) && dimmer > 0;
            boolean unchanged = dimmer == lastDimmer && strobe == lastStrobe
                    && r == lastR && g == lastG && b == lastB && w == lastW;

            if (unchanged && !strobing) {
                return false;
            }

            double wNorm = ChannelMapping.toNormalized(w);
            double rNorm = (r > 0 || g > 0 || b > 0 || w > 0) ? ChannelMapping.toNormalized(r) : 1.0;
            double gNorm = (r > 0 || g > 0 || b > 0 || w > 0) ? ChannelMapping.toNormalized(g) : 0.95;
            double bNorm = (r > 0 || g > 0 || b > 0 || w > 0) ? ChannelMapping.toNormalized(b) : 0.90;

            double dimNorm = ChannelMapping.toNormalized(dimmer);
            double strobeHz = strobing ? ChannelMapping.calculateStrobeHz(strobe) : 0.0;

            boolean sceneMutated = beamNode.update(dimNorm, rNorm, gNorm, bNorm, wNorm, strobing, strobeHz);
            updateSpotLight(dimNorm, rNorm, gNorm, bNorm, wNorm, strobing, strobeHz);
            if (dimmer != lastDimmer || r != lastR || g != lastG || b != lastB || w != lastW) {
                if (updateLens(dimNorm, rNorm, gNorm, bNorm, wNorm)) {
                    sceneMutated = true;
                }
            }

            lastDimmer = dimmer;
            lastStrobe = strobe;
            lastR = r;
            lastG = g;
            lastB = b;
            lastW = w;
            return sceneMutated;
        }
    }

    private boolean applyDynamicDmx(byte[] universeData, int start) {
        DmxMode mode = fixture.dmxMode();
        int panOffset = mode.findChannelOffset(ChannelType.PAN);
        int panFineOffset = mode.findChannelOffset(ChannelType.PAN_FINE);
        int tiltOffset = mode.findChannelOffset(ChannelType.TILT);
        int tiltFineOffset = mode.findChannelOffset(ChannelType.TILT_FINE);
        int dimmerOffset = mode.findChannelOffset(ChannelType.DIMMER);
        int shutterOffset = mode.findChannelOffset(ChannelType.SHUTTER);
        int rOffset = mode.findChannelOffset(ChannelType.RED);
        int gOffset = mode.findChannelOffset(ChannelType.GREEN);
        int bOffset = mode.findChannelOffset(ChannelType.BLUE);
        int wOffset = mode.findChannelOffset(ChannelType.WHITE);
        int amberOffset = mode.findChannelOffset(ChannelType.AMBER);

        int panCoarse = (panOffset >= 0 && start + panOffset < universeData.length) ? (universeData[start + panOffset] & 0xFF) : 0;
        int panFine = (panFineOffset >= 0 && start + panFineOffset < universeData.length) ? (universeData[start + panFineOffset] & 0xFF) : 0;
        int tiltCoarse = (tiltOffset >= 0 && start + tiltOffset < universeData.length) ? (universeData[start + tiltOffset] & 0xFF) : 128;
        int tiltFine = (tiltFineOffset >= 0 && start + tiltFineOffset < universeData.length) ? (universeData[start + tiltFineOffset] & 0xFF) : 0;

        int dimmer = (dimmerOffset >= 0 && start + dimmerOffset < universeData.length) ? (universeData[start + dimmerOffset] & 0xFF) : 255;
        int strobe = (shutterOffset >= 0 && start + shutterOffset < universeData.length) ? (universeData[start + shutterOffset] & 0xFF) : 0;

        int r = (rOffset >= 0 && start + rOffset < universeData.length) ? (universeData[start + rOffset] & 0xFF) : 0;
        int g = (gOffset >= 0 && start + gOffset < universeData.length) ? (universeData[start + gOffset] & 0xFF) : 0;
        int b = (bOffset >= 0 && start + bOffset < universeData.length) ? (universeData[start + bOffset] & 0xFF) : 0;
        int w = (wOffset >= 0 && start + wOffset < universeData.length) ? (universeData[start + wOffset] & 0xFF) : 0;
        int amber = (amberOffset >= 0 && start + amberOffset < universeData.length) ? (universeData[start + amberOffset] & 0xFF) : 0;

        if (amber > 0) {
            r = Math.min(255, r + amber);
            g = Math.min(255, g + (int) (amber * 0.6));
        }

        if (dimmerOffset < 0 && (rOffset >= 0 || gOffset >= 0 || bOffset >= 0 || wOffset >= 0 || amberOffset >= 0)) {
            dimmer = Math.max(Math.max(r, g), Math.max(Math.max(b, w), amber));
        }

        boolean panInv = fixture.panInvert();
        boolean tiltInv = fixture.tiltInvert();
        boolean strobing = ChannelMapping.isStrobing(strobe) && dimmer > 0;

        boolean unchanged = panCoarse == lastPanCoarse && panFine == lastPanFine
                && tiltCoarse == lastTiltCoarse && tiltFine == lastTiltFine
                && dimmer == lastDimmer && strobe == lastStrobe
                && r == lastR && g == lastG && b == lastB && w == lastW
                && panInv == lastPanInvert && tiltInv == lastTiltInvert;

        if (unchanged && !strobing) {
            return false;
        }

        boolean sceneMutated = false;

        if (fixture.isMovingHead()) {
            if (panCoarse != lastPanCoarse || panFine != lastPanFine || panInv != lastPanInvert) {
                panRotate.setAngle(ChannelMapping.calculatePanAngle(panCoarse, panFine, 540.0, panInv));
                lastPanCoarse = panCoarse;
                lastPanFine = panFine;
                lastPanInvert = panInv;
                sceneMutated = true;
            }
            if (tiltCoarse != lastTiltCoarse || tiltFine != lastTiltFine || tiltInv != lastTiltInvert) {
                tiltRotate.setAngle(ChannelMapping.calculateTiltAngle(tiltCoarse, tiltFine, 270.0, tiltInv));
                lastTiltCoarse = tiltCoarse;
                lastTiltFine = tiltFine;
                lastTiltInvert = tiltInv;
                sceneMutated = true;
            }
            if (sceneMutated) {
                updateBeamGeometry();
            }
        }

        boolean appearanceChanged = dimmer != lastDimmer || strobe != lastStrobe
                || r != lastR || g != lastG || b != lastB || w != lastW || strobing;

        if (appearanceChanged) {
            double wNorm = ChannelMapping.toNormalized(w);
            double rNorm = (r > 0 || g > 0 || b > 0 || w > 0) ? ChannelMapping.toNormalized(r) : 1.0;
            double gNorm = (r > 0 || g > 0 || b > 0 || w > 0) ? ChannelMapping.toNormalized(g) : 0.95;
            double bNorm = (r > 0 || g > 0 || b > 0 || w > 0) ? ChannelMapping.toNormalized(b) : 0.90;

            double dimNorm = ChannelMapping.toNormalized(dimmer);
            double strobeHz = strobing ? ChannelMapping.calculateStrobeHz(strobe) : 0.0;

            if (beamNode.update(dimNorm, rNorm, gNorm, bNorm, wNorm, strobing, strobeHz)) {
                sceneMutated = true;
            }
            updateSpotLight(dimNorm, rNorm, gNorm, bNorm, wNorm, strobing, strobeHz);
            if (dimmer != lastDimmer || r != lastR || g != lastG || b != lastB || w != lastW) {
                if (updateLens(dimNorm, rNorm, gNorm, bNorm, wNorm)) {
                    sceneMutated = true;
                }
            }
            lastDimmer = dimmer;
            lastStrobe = strobe;
            lastR = r;
            lastG = g;
            lastB = b;
            lastW = w;
        }

        return sceneMutated;
    }

    private boolean updateLens(double dimNorm, double rNorm, double gNorm, double bNorm, double wNorm) {
        if (dimNorm > 0.01) {
            Color lensColor = Color.color(
                    Math.min(1.0, rNorm + (wNorm * 0.95)),
                    Math.min(1.0, gNorm + (wNorm * 0.95)),
                    Math.min(1.0, bNorm + (wNorm * 0.85))
            );
            lensMaterial.setDiffuseColor(lensColor);
            if (!lastLensLit) {
                lensMaterial.setSpecularColor(Color.WHITE);
                lastLensLit = true;
            }
            return true;
        } else if (lastLensLit) {
            lensMaterial.setDiffuseColor(LENS_OFF_COLOR);
            lensMaterial.setSpecularColor(Color.TRANSPARENT);
            lastLensLit = false;
            return true;
        }
        return false;
    }

    private void updateSpotLight(double dimNorm, double rNorm, double gNorm, double bNorm, double wNorm, boolean strobing, double strobeHz) {
        if (!realSpotLightEnabled || spotLight == null) {
            if (spotLight != null && spotLight.isLightOn()) {
                spotLight.setLightOn(false);
            }
            return;
        }

        if (dimNorm <= 0.001) {
            if (spotLight.isLightOn()) {
                spotLight.setLightOn(false);
            }
            return;
        }

        if (strobing && strobeHz > 0) {
            long now = System.currentTimeMillis();
            long periodMs = (long) (1000.0 / strobeHz);
            boolean strobeOn = ((now / Math.max(1, periodMs / 2)) % 2) == 0;
            if (!strobeOn) {
                if (spotLight.isLightOn()) {
                    spotLight.setLightOn(false);
                }
                return;
            }
        }

        double r = Math.min(1.0, rNorm + (wNorm * 0.95)) * dimNorm;
        double g = Math.min(1.0, gNorm + (wNorm * 0.95)) * dimNorm;
        double b = Math.min(1.0, bNorm + (wNorm * 0.85)) * dimNorm;

        if (r < 0.001 && g < 0.001 && b < 0.001) {
            r = dimNorm;
            g = dimNorm * 0.95;
            b = dimNorm * 0.90;
        }

        spotLight.setColor(Color.color(r, g, b));
        if (!spotLight.isLightOn()) {
            spotLight.setLightOn(true);
        }
    }

    public Fixture getFixture() {
        return fixture;
    }
}
