package de.exit.artnet2view.service;

import de.exit.artnet2view.core.artnet.DmxUniverseBuffer;
import de.exit.artnet2view.core.model.RigProject;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link LwjglVisualizerService}.
 */
class LwjglVisualizerServiceTest {

    @Test
    @DisplayName("Should initialize in stopped state")
    void shouldInitializeInStoppedState() {
        LwjglVisualizerService service = new LwjglVisualizerService();
        assertThat(service.isVisualizerRunning()).isFalse();
    }

    @Test
    @DisplayName("Should start and stop visualizer runner and notify listeners")
    void shouldStartAndStopVisualizer() throws InterruptedException {
        CountDownLatch startedLatch = new CountDownLatch(1);
        CountDownLatch stopSignal = new CountDownLatch(1);
        AtomicBoolean runnerExecuted = new AtomicBoolean(false);

        LwjglVisualizerService.WindowRunner dummyRunner = (projectRef, buffer, shouldRun) -> {
            runnerExecuted.set(true);
            startedLatch.countDown();
            try {
                stopSignal.await(2, TimeUnit.SECONDS);
            } catch (InterruptedException ignored) {
            }
        };

        LwjglVisualizerService service = new LwjglVisualizerService(dummyRunner);
        AtomicBoolean statusNotified = new AtomicBoolean(false);
        service.setOnStatusChanged(statusNotified::set);

        RigProject project = new RigProject("Test Rig");
        DmxUniverseBuffer buffer = new DmxUniverseBuffer();

        service.startVisualizer(project, buffer);

        boolean started = startedLatch.await(1, TimeUnit.SECONDS);
        assertThat(started).isTrue();
        assertThat(service.isVisualizerRunning()).isTrue();
        assertThat(statusNotified.get()).isTrue();

        // Now stop
        stopSignal.countDown();
        service.stopVisualizer();

        assertThat(service.isVisualizerRunning()).isFalse();
        assertThat(statusNotified.get()).isFalse();
    }

    @Test
    @DisplayName("Should ignore redundant start calls when already running")
    void shouldIgnoreRedundantStartCalls() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        LwjglVisualizerService.WindowRunner dummyRunner = (projectRef, buffer, shouldRun) -> {
            latch.countDown();
            while (shouldRun.get()) {
                try {
                    Thread.sleep(10);
                } catch (InterruptedException e) {
                    break;
                }
            }
        };

        LwjglVisualizerService service = new LwjglVisualizerService(dummyRunner);
        RigProject project = new RigProject("Test Rig");
        DmxUniverseBuffer buffer = new DmxUniverseBuffer();

        service.startVisualizer(project, buffer);
        latch.await(1, TimeUnit.SECONDS);

        assertThat(service.isVisualizerRunning()).isTrue();

        // Second start call should be a no-op
        service.startVisualizer(project, buffer);
        assertThat(service.isVisualizerRunning()).isTrue();
        service.stopVisualizer();
    }

    @Test
    @DisplayName("Should clamp and store haze density between 0.0 and 1.0")
    void shouldClampHazeDensity() {
        LwjglVisualizerService service = new LwjglVisualizerService();
        assertThat(service.getHazeDensity()).isEqualTo(0.35f);

        service.setHazeDensity(0.75f);
        assertThat(service.getHazeDensity()).isEqualTo(0.75f);

        service.setHazeDensity(1.5f);
        assertThat(service.getHazeDensity()).isEqualTo(1.0f);

        service.setHazeDensity(-0.4f);
        assertThat(service.getHazeDensity()).isEqualTo(0.0f);
    }
}
