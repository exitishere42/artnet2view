package de.exit.artnet2view.ui.dialog;

import de.exit.artnet2view.service.UpdateService;
import javafx.application.Platform;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link AboutUpdateDialog}.
 */
class AboutUpdateDialogTest {

    @BeforeAll
    static void initJavaFx() {
        try {
            Platform.startup(() -> {});
        } catch (IllegalStateException ignored) {
            // JavaFX toolkit already active
        }
    }

    @Test
    @DisplayName("Should initialize update dialog card with version info")
    void shouldInitializeUpdateDialogCard() {
        AboutUpdateDialog dialog = new AboutUpdateDialog(null);

        assertThat(dialog.getStyleClass()).contains("settings-dialog-card");
        assertThat(dialog.getLblCurrentVersion().getText()).contains(UpdateService.CURRENT_VERSION);
        assertThat(dialog.getLblCurrentTimestamp()).isNotNull();
        assertThat(dialog.getLblLatestTimestamp()).isNotNull();
        assertThat(dialog.getBtnChannelRelease()).isNotNull();
        assertThat(dialog.getBtnChannelSnapshot()).isNotNull();
        assertThat(dialog.getBtnClose()).isNotNull();
    }

    @Test
    @DisplayName("Should invoke close callback on close button click")
    void shouldInvokeCloseCallback() {
        AtomicBoolean closed = new AtomicBoolean(false);
        AboutUpdateDialog dialog = new AboutUpdateDialog(() -> closed.set(true));

        dialog.getBtnClose().fire();
        assertThat(closed.get()).isTrue();
    }
}
