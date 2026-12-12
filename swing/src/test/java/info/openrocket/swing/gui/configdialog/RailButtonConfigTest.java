package info.openrocket.swing.gui.configdialog;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import javax.swing.JDialog;
import javax.swing.JLabel;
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
import info.openrocket.core.document.OpenRocketDocumentFactory;
import info.openrocket.core.plugin.PluginModule;
import info.openrocket.core.rocketcomponent.RailButton;
import info.openrocket.core.rocketcomponent.Rocket;
import info.openrocket.core.startup.Application;
import info.openrocket.core.util.TestRockets;
import info.openrocket.swing.ServicesForTesting;
import info.openrocket.swing.gui.watcher.WatchService;
import info.openrocket.swing.gui.watcher.WatchServiceImpl;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Drives the real rail button dialog, so it needs a display and is skipped when headless.
 */
class RailButtonConfigTest {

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

	private static JTabbedPane findTabs(Container container) {
		for (Component c : container.getComponents()) {
			if (c instanceof JTabbedPane tabs) {
				return tabs;
			}
			if (c instanceof Container child) {
				JTabbedPane found = findTabs(child);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	/** The spinner that follows the label with the given text. */
	private static JSpinner spinnerAfterLabel(Container container, String label) {
		Component[] children = container.getComponents();
		for (int i = 0; i < children.length; i++) {
			if (children[i] instanceof JLabel l && label.equals(l.getText()) && i + 1 < children.length
					&& children[i + 1] instanceof JSpinner spinner) {
				return spinner;
			}
			if (children[i] instanceof Container child) {
				JSpinner found = spinnerAfterLabel(child, label);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	@Test
	void rotationSpinnerStopsAtHalfATurn() throws Exception {
		// The rotation was bounded to \u00b1180 radians, so the spinner offered angles past 180\u00b0 that the
		// rail button then clamped
		assumeFalse(GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() -> {
			Rocket rocket = TestRockets.makeEstesAlphaIII();
			RailButton button = new RailButton();
			rocket.getChild(0).getChild(1).addChild(button);
			button.setAngleOffset(Math.PI);
			OpenRocketDocument document = OpenRocketDocumentFactory.createDocumentFromRocket(rocket);
			JDialog dialog = new JDialog();
			try {
				RailButtonConfig config = new RailButtonConfig(document, button, dialog);
				// The Appearance tab has a "Rotation:" spinner of its own, so look in the General tab only
				Container general = (Container) findTabs(config).getComponentAt(0);
				JSpinner rotation = spinnerAfterLabel(general, Application.getTranslator().get("RailBtnCfg.lbl.Angle"));
				assertNotNull(rotation);
				assertNull(rotation.getModel().getNextValue());

				button.setAngleOffset(-Math.PI);
				assertNull(rotation.getModel().getPreviousValue());
				button.setAngleOffset(0);
				assertNotNull(rotation.getModel().getNextValue());
			} finally {
				dialog.dispose();
			}
		});
	}
}
