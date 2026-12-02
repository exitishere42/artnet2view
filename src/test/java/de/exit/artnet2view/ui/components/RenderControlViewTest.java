package de.exit.artnet2view.ui.components;

import javafx.application.Platform;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link RenderControlView}.
 */
class RenderControlViewTest {

    @BeforeAll
    static void initJavaFx() {
        try {
            Platform.startup(() -> {});
        } catch (IllegalStateException ignored) {
            // Already started
        }
    }

    @Test
    @DisplayName("Should initialize with default idle state and render button")
    void shouldInitializeWithDefaultIdleState() {
        RenderControlView view = new RenderControlView();

        assertThat(view.getRenderButton()).isNotNull();
        assertThat(view.getRenderButton().getText()).contains("Render Stage");
        assertThat(view.isVisualizerRunning()).isFalse();
    }

    @Test
    @DisplayName("Should trigger toggle callback on render button click")
    void shouldTriggerToggleCallbackOnButtonClick() {
        RenderControlView view = new RenderControlView();
        AtomicBoolean triggered = new AtomicBoolean(false);
        view.setOnToggleRender(() -> triggered.set(true));

        view.getRenderButton().fire();

        assertThat(triggered.get()).isTrue();
    }

    @Test
    @DisplayName("Should update UI when visualizer state changes")
    void shouldUpdateUiWhenVisualizerStateChanges() {
        RenderControlView view = new RenderControlView();

        view.setVisualizerRunning(true);
        assertThat(view.isVisualizerRunning()).isTrue();
        assertThat(view.getRenderButton().getText()).containsIgnoringCase("stoppen");

        view.setVisualizerRunning(false);
        assertThat(view.isVisualizerRunning()).isFalse();
        assertThat(view.getRenderButton().getText()).contains("Render Stage");
    }

    @Test
    @DisplayName("Should update project statistics labels")
    void shouldUpdateProjectStatisticsLabels() {
        RenderControlView view = new RenderControlView();

        view.setProjectSummary("Rock Festival 2026", 16, 4);

        assertThat(view.getProjectSummaryLabel().getText()).contains("Rock Festival 2026");
        assertThat(view.getFixtureCountLabel().getText()).contains("16");
        assertThat(view.getTrussCountLabel().getText()).contains("4");
    }

    @Test
    @DisplayName("Should initialize haze slider at 35% and notify listener on change")
    void shouldProvideHazeSliderWithCallback() {
        RenderControlView view = new RenderControlView();

        assertThat(view.getHazeSlider()).isNotNull();
        assertThat(view.getHazeDensity()).isEqualTo(0.35f);

        java.util.concurrent.atomic.AtomicReference<Float> received = new java.util.concurrent.atomic.AtomicReference<>();
        view.setOnHazeChanged(received::set);

        view.getHazeSlider().setValue(0.85);

        assertThat(view.getHazeDensity()).isCloseTo(0.85f, org.assertj.core.api.Assertions.within(0.001f));
        assertThat(received.get()).isCloseTo(0.85f, org.assertj.core.api.Assertions.within(0.001f));
    }
}
