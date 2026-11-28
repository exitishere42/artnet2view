package de.exit.artnet2view.ui.dialog;

import de.exit.artnet2view.core.fixture.ChannelDefinition;
import de.exit.artnet2view.core.fixture.ChannelType;
import de.exit.artnet2view.core.fixture.DmxMode;
import de.exit.artnet2view.core.fixture.FixtureDefinition;
import de.exit.artnet2view.core.model.Fixture;
import de.exit.artnet2view.service.DatabaseService;
import de.exit.artnet2view.service.FixtureLibraryService;
import de.exit.artnet2view.service.RigRepository;
import de.exit.artnet2view.service.RigService;
import javafx.application.Platform;
import javafx.scene.Node;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class FixturePatchDialogTest {

    private DatabaseService databaseService;
    private RigRepository rigRepository;
    private RigService rigService;
    private FixtureLibraryService libraryService;

    @BeforeAll
    static void initJavaFX() {
        try {
            Platform.startup(() -> {});
        } catch (IllegalStateException ignored) {
            // Already initialized
        }
    }

    @BeforeEach
    void setUp() {
        this.databaseService = new DatabaseService("jdbc:h2:mem:patch_dialog_test_" + System.nanoTime() + ";DB_CLOSE_DELAY=-1");
        this.rigRepository = new RigRepository(databaseService);
        this.rigService = new RigService(rigRepository);
        this.libraryService = new FixtureLibraryService();
    }

    @AfterEach
    void tearDown() {
        if (databaseService != null) {
            databaseService.close();
        }
    }

    @Test
    @DisplayName("FixturePatchDialog initializes with manufacturers and allows patching")
    void testPatchDialogWorkflow() {
        AtomicReference<Node> shownNode = new AtomicReference<>();
        AtomicBoolean hidden = new AtomicBoolean(false);
        AtomicBoolean stageModified = new AtomicBoolean(false);
        AtomicLong idSeq = new AtomicLong(100);

        FixturePatchDialog dialog = new FixturePatchDialog(
                shownNode::set,
                () -> hidden.set(true),
                libraryService,
                rigService,
                () -> stageModified.set(true),
                idSeq::incrementAndGet
        );

        assertThat(dialog.getView()).isNotNull();
        assertThat(dialog.getComboManufacturer().getItems()).isNotEmpty();
        assertThat(dialog.getComboModel().getItems()).isNotEmpty();
        assertThat(dialog.getComboMode().getItems()).isNotEmpty();

        // Check defaults
        assertThat(dialog.getSpinnerUniverse().getValue()).isEqualTo(1);
        assertThat(dialog.getSpinnerAddress().getValue()).isEqualTo(1);
        assertThat(dialog.getSpinnerQuantity().getValue()).isEqualTo(1);

        // Set quantity to 2
        dialog.getSpinnerQuantity().getValueFactory().setValue(2);
        dialog.getSpinnerAddress().getValueFactory().setValue(10);

        // Execute patch
        dialog.getBtnPatch().fire();

        assertThat(stageModified.get()).isTrue();
        assertThat(hidden.get()).isTrue();

        List<Fixture> fixtures = rigService.getActiveProject().getFixtures();
        assertThat(fixtures).hasSize(2);
        assertThat(fixtures.get(0).startChannel()).isEqualTo(10);
        int channelCount = fixtures.get(0).channelCount();
        assertThat(fixtures.get(1).startChannel()).isEqualTo(10 + channelCount);
        assertThat(fixtures.get(0).dmxMode()).isNotNull();
    }

    @Test
    @DisplayName("Search field filters models")
    void testSearchFiltering() {
        FixturePatchDialog dialog = new FixturePatchDialog(
                node -> {},
                () -> {},
                libraryService,
                rigService,
                () -> {},
                () -> 1L
        );

        dialog.getSearchField().setText("Spot");
        List<FixtureDefinition> items = dialog.getComboModel().getItems();
        assertThat(items).isNotEmpty();
        assertThat(items.stream().allMatch(f -> f.getModel().toLowerCase().contains("spot") || f.getManufacturer().toLowerCase().contains("spot"))).isTrue();

        dialog.getSearchField().setText("");
        assertThat(dialog.getComboManufacturer().getItems()).isNotEmpty();
    }
}
