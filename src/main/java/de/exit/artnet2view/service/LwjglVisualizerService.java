package de.exit.artnet2view.service;

import de.exit.artnet2view.core.artnet.DmxUniverseBuffer;
import de.exit.artnet2view.core.model.RigProject;
import de.exit.artnet2view.ui.opengl.LwjglStageWindow;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Service managing the lifecycle, background thread execution, and data synchronization
 * for the external LWJGL OpenGL 3D stage visualizer window.
 */
public class LwjglVisualizerService {

    private static final Logger log = LoggerFactory.getLogger(LwjglVisualizerService.class);

    @FunctionalInterface
    public interface WindowRunner {
        /**
         * Executes the window render loop.
         *
         * @param projectRef reference to current rig project (updated dynamically)
         * @param dmxBuffer DMX buffer receiving real-time Art-Net frames
         * @param runningFlag flag indicating if window should stay open
         */
        void run(AtomicReference<RigProject> projectRef, DmxUniverseBuffer dmxBuffer, AtomicBoolean runningFlag);
    }

    private final WindowRunner windowRunner;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicReference<RigProject> projectRef = new AtomicReference<>();
    private final AtomicReference<Float> hazeDensityRef = new AtomicReference<>(0.35f);
    private Thread visualizerThread;
    private Consumer<Boolean> onStatusChanged;

    /**
     * Constructs service with default OpenGL window runner.
     */
    public LwjglVisualizerService() {
        this.windowRunner = (pRef, buf, flag) -> {
            LwjglStageWindow window = new LwjglStageWindow(pRef, buf, flag, this::getHazeDensity);
            window.run();
        };
    }

    /**
     * Constructs service with a custom or mock window runner for testing.
     *
     * @param windowRunner custom window runner
     */
    public LwjglVisualizerService(WindowRunner windowRunner) {
        this.windowRunner = windowRunner != null ? windowRunner : (pRef, buf, flag) -> {};
    }

    /**
     * Sets the volumetric haze density factor for the 3D beam shader.
     *
     * @param density haze density between {@code 0.0} (no haze) and {@code 1.0} (dense haze)
     */
    public void setHazeDensity(float density) {
        float clamped = Math.max(0.0f, Math.min(1.0f, density));
        hazeDensityRef.set(clamped);
    }

    /**
     * Returns the current volumetric haze density factor ({@code 0.0} to {@code 1.0}).
     *
     * @return haze density
     */
    public float getHazeDensity() {
        return hazeDensityRef.get();
    }

    /**
     * Starts the external LWJGL 3D stage window on a dedicated background thread.
     *
     * @param project the active rig project to render
     * @param dmxBuffer the DMX universe buffer for real-time fixture lighting
     */
    public synchronized void startVisualizer(RigProject project, DmxUniverseBuffer dmxBuffer) {
        if (running.get()) {
            log.info("LWJGL visualizer is already running.");
            return;
        }

        projectRef.set(project);
        running.set(true);

        this.visualizerThread = new Thread(() -> {
            log.info("LWJGL visualizer thread started.");
            notifyStatus(true);
            try {
                windowRunner.run(projectRef, dmxBuffer, running);
            } catch (Exception e) {
                log.error("Error in LWJGL visualizer render loop", e);
            } finally {
                running.set(false);
                notifyStatus(false);
                log.info("LWJGL visualizer thread terminated.");
            }
        }, "LWJGL-Visualizer-Thread");

        visualizerThread.start();
    }

    /**
     * Stops the running visualizer and waits for the background thread to exit.
     */
    public synchronized void stopVisualizer() {
        if (!running.get()) {
            return;
        }
        log.info("Stopping LWJGL visualizer...");
        running.set(false);
        if (visualizerThread != null && visualizerThread.isAlive()) {
            try {
                visualizerThread.join(3000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /**
     * Updates the rig project rendered by the active visualizer without restarting the window.
     *
     * @param project updated rig project
     */
    public void updateProject(RigProject project) {
        projectRef.set(project);
    }

    /**
     * @return true if the visualizer window is currently running
     */
    public boolean isVisualizerRunning() {
        return running.get();
    }

    /**
     * Sets callback invoked when visualizer status changes between running and stopped.
     *
     * @param onStatusChanged status callback
     */
    public void setOnStatusChanged(Consumer<Boolean> onStatusChanged) {
        this.onStatusChanged = onStatusChanged;
    }

    private void notifyStatus(boolean isRunning) {
        if (onStatusChanged != null) {
            try {
                onStatusChanged.accept(isRunning);
            } catch (Exception e) {
                log.warn("Failed to notify visualizer status listener", e);
            }
        }
    }
}
