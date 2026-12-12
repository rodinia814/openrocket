package info.openrocket.swing.gui.configdialog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.JDialog;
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
import info.openrocket.core.rocketcomponent.Parachute;
import info.openrocket.core.rocketcomponent.Rocket;
import info.openrocket.core.startup.Application;
import info.openrocket.core.util.TestRockets;
import info.openrocket.swing.ServicesForTesting;
import info.openrocket.swing.gui.watcher.WatchService;
import info.openrocket.swing.gui.watcher.WatchServiceImpl;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Drives the real parachute dialog, so it needs a display and is skipped when headless.
 */
class ParachuteConfigTest {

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

	private static void collectRawKeyTooltips(Container container, List<String> found) {
		for (Component c : container.getComponents()) {
			if (c instanceof JComponent jc) {
				String tip = jc.getToolTipText();
				if (tip != null && tip.startsWith("ParachuteCfg.")) {
					found.add(tip);
				}
			}
			if (c instanceof Container child) {
				collectRawKeyTooltips(child, found);
			}
		}
	}

	@Test
	void noTooltipShowsARawMessageKey() throws Exception {
		// The radial position Reset button used to show "ParachuteCfg.but.ResetRadial.ttip" as its tooltip
		assumeFalse(GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() -> {
			Rocket rocket = TestRockets.makeEstesAlphaIII();
			Parachute parachute = new Parachute();
			rocket.getChild(0).getChild(1).addChild(parachute);
			OpenRocketDocument document = OpenRocketDocumentFactory.createDocumentFromRocket(rocket);
			JDialog dialog = new JDialog();
			try {
				ParachuteConfig config = new ParachuteConfig(document, parachute, dialog);
				List<String> rawKeys = new ArrayList<>();
				collectRawKeyTooltips(config, rawKeys);
				assertEquals(List.of(), rawKeys);
			} finally {
				dialog.dispose();
			}
		});
	}
}
