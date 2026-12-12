package info.openrocket.swing.gui.configdialog;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;

import javax.swing.JDialog;
import javax.swing.JRadioButton;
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
import info.openrocket.core.document.OpenRocketDocumentFactory;
import info.openrocket.core.preferences.ApplicationPreferences;
import info.openrocket.core.rocketcomponent.InnerTube;
import info.openrocket.core.rocketcomponent.Rocket;
import info.openrocket.core.startup.Application;
import info.openrocket.core.plugin.PluginModule;
import info.openrocket.core.util.TestRockets;
import info.openrocket.swing.ServicesForTesting;
import info.openrocket.swing.gui.watcher.WatchService;
import info.openrocket.swing.gui.watcher.WatchServiceImpl;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Drives the real inner tube dialog, so it needs a display and is skipped when headless.
 */
class InnerTubeConfigTest {

	private static final String PREF_SEPARATION_RELATIVE = "InnerTubeSeparationRelative";

	@BeforeAll
	static void setUpApplication() {
		// The dialog's preset selector and appearance tab need these services; empty databases will do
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

	private static JRadioButton findRadioButton(Container container, String text) {
		for (Component c : container.getComponents()) {
			if (c instanceof JRadioButton button && text.equals(button.getText())) {
				return button;
			}
			if (c instanceof Container child) {
				JRadioButton found = findRadioButton(child, text);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	@Test
	void choosingRelativeClusterSeparationIsRemembered() throws Exception {
		// Choosing "Relative" used to store false, so the dialog always reopened in absolute mode
		assumeFalse(GraphicsEnvironment.isHeadless());
		ApplicationPreferences prefs = Application.getPreferences();
		SwingUtilities.invokeAndWait(() -> {
			Rocket rocket = TestRockets.makeEstesAlphaIII();
			InnerTube tube = new InnerTube();
			rocket.getChild(0).getChild(1).addChild(tube);
			OpenRocketDocument document = OpenRocketDocumentFactory.createDocumentFromRocket(rocket);
			JDialog dialog = new JDialog();
			try {
				InnerTubeConfig config = new InnerTubeConfig(document, tube, dialog);
				JRadioButton relative = findRadioButton(config,
						Application.getTranslator().get("InnerTubeCfg.radioBut.Relative"));
				JRadioButton absolute = findRadioButton(config,
						Application.getTranslator().get("InnerTubeCfg.radioBut.Absolute"));
				assertNotNull(relative);
				assertNotNull(absolute);

				absolute.setSelected(true);
				assertFalse(prefs.getBoolean(PREF_SEPARATION_RELATIVE, true));
				relative.setSelected(true);
				assertTrue(prefs.getBoolean(PREF_SEPARATION_RELATIVE, false));
			} finally {
				dialog.dispose();
				prefs.putBoolean(PREF_SEPARATION_RELATIVE, true);
			}
		});
	}
}
