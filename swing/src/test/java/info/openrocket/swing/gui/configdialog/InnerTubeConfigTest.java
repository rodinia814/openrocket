package info.openrocket.swing.gui.configdialog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;

import javax.swing.AbstractButton;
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
import info.openrocket.core.rocketcomponent.BodyTube;
import info.openrocket.core.rocketcomponent.ClusterConfiguration;
import info.openrocket.core.rocketcomponent.InnerTube;
import info.openrocket.core.rocketcomponent.PodSet;
import info.openrocket.core.rocketcomponent.Rocket;
import info.openrocket.core.rocketcomponent.RocketComponent;
import info.openrocket.core.rocketcomponent.position.RadiusMethod;
import info.openrocket.core.startup.Application;
import info.openrocket.core.plugin.PluginModule;
import info.openrocket.core.util.CoordinateIF;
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

	private static AbstractButton findButton(Container container, String text) {
		for (Component c : container.getComponents()) {
			if (c instanceof AbstractButton button && text.equals(button.getText())) {
				return button;
			}
			if (c instanceof Container child) {
				AbstractButton found = findButton(child, text);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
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

	@Test
	void splittingAClusterInAnOffsetPodKeepsEachTubeWhereItWas() throws Exception {
		// The split used each tube's position in the rocket as its offset from the parent, so in a pod set of two
		// copies it made a tube per copy and moved each by the pod's offset
		assumeFalse(GraphicsEnvironment.isHeadless());
		Rocket rocket = TestRockets.makeEstesAlphaIII();
		PodSet pods = new PodSet();
		pods.setInstanceCount(2);
		pods.setRadiusMethod(RadiusMethod.FREE);
		pods.setRadiusOffset(0.1);
		rocket.getChild(0).getChild(1).addChild(pods);
		BodyTube podTube = new BodyTube();
		pods.addChild(podTube);
		InnerTube tube = new InnerTube();
		tube.setClusterConfiguration(ClusterConfiguration.CONFIGURATIONS[1]);
		podTube.addChild(tube);
		CoordinateIF[] before = tube.getInstanceOffsets();
		assertEquals(2, before.length);
		OpenRocketDocument document = OpenRocketDocumentFactory.createDocumentFromRocket(rocket);

		JDialog dialog = new JDialog();
		try {
			SwingUtilities.invokeAndWait(() -> {
				InnerTubeConfig config = new InnerTubeConfig(document, tube, dialog);
				AbstractButton split = findButton(config, Application.getTranslator().get("InnerTubeCfg.but.Splitcluster"));
				assertNotNull(split);
				split.doClick();
			});
			// The split runs in a later event
			SwingUtilities.invokeAndWait(() -> { });
		} finally {
			SwingUtilities.invokeAndWait(dialog::dispose);
		}

		assertEquals(2, podTube.getChildCount());
		for (int i = 0; i < 2; i++) {
			RocketComponent child = podTube.getChild(i);
			InnerTube single = (InnerTube) child;
			assertEquals(1, single.getInstanceCount());
			assertEquals(before[i].getY(), single.getRadialShiftY(), 1e-12);
			assertEquals(before[i].getZ(), single.getRadialShiftZ(), 1e-12);
		}
	}
}
