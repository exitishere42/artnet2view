package de.exit.artnet2view.ui.dialog;

import de.exit.artnet2view.core.model.UpdateChannel;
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
    @DisplayName("Should initialize update dialog card with channel switcher and version info")
    void shouldInitializeUpdateDialogCard() {
        AboutUpdateDialog dialog = new AboutUpdateDialog(null);

        assertThat(dialog.getStyleClass()).contains("settings-dialog-card");
        assertThat(dialog.getLblCurrentVersion().getText()).contains(UpdateService.CURRENT_VERSION);
        assertThat(dialog.getBtnClose()).isNotNull();
        assertThat(dialog.getBtnChannelRelease()).isNotNull();
        assertThat(dialog.getBtnChannelSnapshot()).isNotNull();
    }

    @Test
    @DisplayName("Should toggle between Release and Snapshot update channels")
    void shouldToggleUpdateChannel() {
        AboutUpdateDialog dialog = new AboutUpdateDialog(null);

        dialog.getBtnChannelRelease().fire();
        assertThat(dialog.getCurrentChannel()).isEqualTo(UpdateChannel.RELEASE);

        dialog.getBtnChannelSnapshot().fire();
        assertThat(dialog.getCurrentChannel()).isEqualTo(UpdateChannel.SNAPSHOT);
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
