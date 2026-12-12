package info.openrocket.swing.gui.configdialog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;

import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Module;
import com.google.inject.util.Modules;

import info.openrocket.core.database.ComponentPresetDao;
import info.openrocket.core.database.ComponentPresetDatabase;
import info.openrocket.core.database.motor.MotorDatabase;
import info.openrocket.core.database.motor.ThrustCurveMotorSetDatabase;
import info.openrocket.core.document.OpenRocketDocument;
import info.openrocket.core.plugin.PluginModule;
import info.openrocket.core.rocketcomponent.AxialStage;
import info.openrocket.core.rocketcomponent.StageSeparationConfiguration;
import info.openrocket.core.rocketcomponent.StageSeparationConfiguration.SeparationEvent;
import info.openrocket.core.startup.Application;
import info.openrocket.core.util.TestRockets;
import info.openrocket.swing.ServicesForTesting;
import info.openrocket.swing.gui.watcher.WatchService;
import info.openrocket.swing.gui.watcher.WatchServiceImpl;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Drives the real stage dialog, so it needs a display and is skipped when headless.
 */
class AxialStageConfigTest {

	@BeforeAll
	static void setUpApplication() {
		Module overrides = new AbstractModule() {
			@Override
			protected void configure() {
				bind(MotorDatabase.class).toInstance(new ThrustCurveMotorSetDatabase());
				bind(ComponentPresetDao.class).toInstance(new ComponentPresetDatabase());
				bind(WatchService.class).to(WatchServiceImpl.class);
			}
		};
		Application.setInjector(Guice.createInjector(Modules.override(new ServicesForTesting()).with(overrides),
				new PluginModule()));
	}

	private static <T extends Component> void collect(Container container, Class<T> type, List<T> found) {
		for (Component c : container.getComponents()) {
			if (type.isInstance(c)) {
				found.add(type.cast(c));
			}
			if (c instanceof Container child) {
				collect(child, type, found);
			}
		}
	}

	@Test
	void separationTabSetsTheSeparationAltitude() throws Exception {
		// The tab offered the specific altitude events but no way to set the altitude they separate at
		assumeFalse(GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() -> {
			OpenRocketDocument document = TestRockets.makeTestRocket_v106_withStageSeparationConfig();
			AxialStage stage = (AxialStage) document.getRocket().getChild(1);
			JDialog dialog = new JDialog();
			try {
				AxialStageConfig config = new AxialStageConfig(document, stage, dialog);
				List<JTabbedPane> tabs = new ArrayList<>();
				collect(config, JTabbedPane.class, tabs);
				Container separation = (Container) tabs.get(0).getComponentAt(0);
				List<JComboBox> combos = new ArrayList<>();
				List<JSpinner> spinners = new ArrayList<>();
				collect(separation, JComboBox.class, combos);
				collect(separation, JSpinner.class, spinners);
				assertEquals(2, spinners.size(), "delay and altitude");
				JSpinner altitude = spinners.get(1);
				StageSeparationConfiguration sepConfig = stage.getSeparationConfiguration();

				combos.get(0).setSelectedItem(SeparationEvent.BURNOUT);
				assertFalse(altitude.isEnabled());
				combos.get(0).setSelectedItem(SeparationEvent.ALTITUDE_DESCENDING);
				assertTrue(altitude.isEnabled());
				assertEquals(SeparationEvent.ALTITUDE_DESCENDING, sepConfig.getSeparationEvent());

				double before = sepConfig.getSeparationAltitude();
				altitude.setValue(altitude.getNextValue());
				assertNotEquals(before, sepConfig.getSeparationAltitude());
			} finally {
				dialog.dispose();
			}
		});
	}
}
