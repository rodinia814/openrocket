package info.openrocket.swing.gui.main.flightconfigpanel;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.io.File;
import java.lang.reflect.Method;
import java.util.List;
import java.util.function.Predicate;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JRadioButton;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Module;
import com.google.inject.util.Modules;

import info.openrocket.core.database.ComponentPresetDao;
import info.openrocket.core.database.ComponentPresetDatabase;
import info.openrocket.core.database.motor.MotorDatabase;
import info.openrocket.core.database.motor.ThrustCurveMotorSetDatabase;
import info.openrocket.core.document.OpenRocketDocument;
import info.openrocket.core.file.GeneralRocketLoader;
import info.openrocket.core.plugin.PluginModule;
import info.openrocket.core.rocketcomponent.AxialStage;
import info.openrocket.core.rocketcomponent.FlightConfigurationId;
import info.openrocket.core.rocketcomponent.MotorMount;
import info.openrocket.core.rocketcomponent.RecoveryDevice;
import info.openrocket.core.rocketcomponent.Rocket;
import info.openrocket.core.rocketcomponent.RocketComponent;
import info.openrocket.core.startup.Application;
import info.openrocket.core.util.ModID;
import info.openrocket.core.util.Pair;
import info.openrocket.swing.ServicesForTesting;
import info.openrocket.swing.gui.dialogs.flightconfiguration.DeploymentSelectionDialog;
import info.openrocket.swing.gui.dialogs.flightconfiguration.IgnitionSelectionDialog;
import info.openrocket.swing.gui.dialogs.flightconfiguration.SeparationSelectionDialog;
import info.openrocket.swing.gui.main.FlightConfigurationPanel;

/**
 * Setting a deployment, separation or ignition default from the flight configuration panels changes every
 * configuration that uses the default, so every one of them must be marked changed, not only the selected one:
 * a simulation's up-to-date status compares its configuration's modification ID.
 * <p>
 * Drives the real dialogs, so it needs a display and is skipped when headless.
 */
public class DefaultConfigurationEditTest {
	private static final String EXAMPLE = "core/src/main/resources/datafiles/examples/Two stage high power rocket.ork";
	private static final long TIMEOUT_MS = 10000;

	private OpenRocketDocument document;
	private Rocket rocket;
	private FlightConfigurationPanel configurationPanel;

	@BeforeAll
	public static void setUpApplication() {
		// The example's motors are embedded in the file, so empty databases will do
		Module overrides = new AbstractModule() {
			@Override
			protected void configure() {
				bind(MotorDatabase.class).toInstance(new ThrustCurveMotorSetDatabase());
				bind(ComponentPresetDao.class).toInstance(new ComponentPresetDatabase());
			}
		};
		Application.setInjector(Guice.createInjector(Modules.override(new ServicesForTesting()).with(overrides),
				new PluginModule()));
	}

	@BeforeEach
	public void loadExample() throws Exception {
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "needs a display for the dialogs");
		// Gradle runs the swing tests in swing/, the IDE may run them in the project root
		File example = new File(EXAMPLE);
		if (!example.isFile()) {
			example = new File("..", EXAMPLE);
		}
		assertTrue(example.isFile(), "missing example " + EXAMPLE);
		document = new GeneralRocketLoader(example).load();
		rocket = document.getRocket();
		assertTrue(rocket.getConfigurationCount() >= 2, "the example needs two flight configurations");
		SwingUtilities.invokeAndWait(() -> configurationPanel = new FlightConfigurationPanel(null, document) {
			@Override
			public void setSelectedComponent(RocketComponent component) {
				// no main window in this test
			}

			@Override
			public void setSelectedComponents(List<RocketComponent> components) {
				// no main window in this test
			}
		});
	}

	@Test
	public void deploymentDefaultMarksEveryConfigurationChanged() throws Exception {
		RecoveryConfigurationPanel[] panel = new RecoveryConfigurationPanel[1];
		SwingUtilities.invokeAndWait(() -> panel[0] = new RecoveryConfigurationPanel(configurationPanel, document, rocket));
		for (RocketComponent c : rocket) {
			if (c instanceof RecoveryDevice device) {
				device.getDeploymentConfigurations().reset();
			}
		}
		editDefault(panel[0], RecoveryDevice.class::isInstance, panel[0]::selectDeployment,
				DeploymentSelectionDialog.class, "DeploymentSelectionDialog.opt.default");
	}

	@Test
	public void separationDefaultMarksEveryConfigurationChanged() throws Exception {
		SeparationConfigurationPanel[] panel = new SeparationConfigurationPanel[1];
		SwingUtilities.invokeAndWait(() -> panel[0] = new SeparationConfigurationPanel(configurationPanel, document, rocket));
		editDefault(panel[0], AxialStage.class::isInstance, panel[0]::selectSeparation,
				SeparationSelectionDialog.class, "SeparationSelectionDialog.opt.default");
	}

	@Test
	public void ignitionDefaultMarksEveryConfigurationChanged() throws Exception {
		MotorConfigurationPanel[] panel = new MotorConfigurationPanel[1];
		SwingUtilities.invokeAndWait(() -> panel[0] = new MotorConfigurationPanel(configurationPanel, document, rocket));
		Method selectIgnition = MotorConfigurationPanel.class.getDeclaredMethod("selectIgnition");
		selectIgnition.setAccessible(true);
		editDefault(panel[0], MotorMount.class::isInstance, () -> {
			try {
				selectIgnition.invoke(panel[0]);
			} catch (ReflectiveOperationException e) {
				throw new RuntimeException(e);
			}
		}, IgnitionSelectionDialog.class, "IgnitionSelectionDialog.opt.default");
	}

	/**
	 * Selects a component in the first configuration, opens the dialog, changes its event, chooses the default
	 * and presses OK, then checks that the second configuration was marked changed.
	 */
	private void editDefault(FlightConfigurablePanel<?> panel, Predicate<Object> isComponent, Runnable openDialog,
			Class<? extends JDialog> dialogClass, String defaultKey) throws Exception {
		List<FlightConfigurationId> ids = rocket.getIds();
		FlightConfigurationId selected = ids.get(0);
		FlightConfigurationId other = ids.get(1);
		SwingUtilities.invokeAndWait(() -> selectCell(panel, selected, isComponent));
		ModID before = rocket.getFlightConfiguration(other).getModID();

		Thread opener = new Thread(() -> {
			try {
				SwingUtilities.invokeAndWait(openDialog);
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});
		opener.start();

		JDialog dialog = waitForDialog(dialogClass);
		String defaultLabel = Application.getTranslator().get(defaultKey);
		String okLabel = Application.getTranslator().get("button.ok");
		SwingUtilities.invokeAndWait(() -> {
			JComboBox<?> event = find(dialog, JComboBox.class, c -> true);
			event.setSelectedIndex((event.getSelectedIndex() + 1) % event.getItemCount());
			JRadioButton defaultButton = find(dialog, JRadioButton.class, b -> defaultLabel.equals(b.getText()));
			assertNotNull(defaultButton, "no default option in the dialog");
			defaultButton.doClick();
			AbstractButton ok = find(dialog, AbstractButton.class, b -> okLabel.equals(b.getText()));
			assertNotNull(ok, "no OK button in the dialog");
			ok.doClick();
		});
		opener.join(TIMEOUT_MS);
		assertFalse(opener.isAlive(), "the dialog did not close");

		assertNotEquals(before, rocket.getFlightConfiguration(other).getModID(),
				"a configuration that uses the changed default must be marked changed");
	}

	private static void selectCell(FlightConfigurablePanel<?> panel, FlightConfigurationId fcid,
			Predicate<Object> isComponent) {
		for (int row = 0; row < panel.table.getRowCount(); row++) {
			for (int col = 0; col < panel.table.getColumnCount(); col++) {
				Object value = panel.table.getValueAt(row, col);
				if (value instanceof Pair<?, ?> pair && fcid.equals(pair.getU()) && isComponent.test(pair.getV())) {
					panel.table.setRowSelectionInterval(row, row);
					panel.table.setColumnSelectionInterval(col, col);
					return;
				}
			}
		}
		fail("no table cell for configuration " + fcid);
	}

	private static JDialog waitForDialog(Class<? extends JDialog> dialogClass) throws InterruptedException {
		long end = System.currentTimeMillis() + TIMEOUT_MS;
		while (System.currentTimeMillis() < end) {
			for (Window w : Window.getWindows()) {
				if (dialogClass.isInstance(w) && w.isShowing()) {
					return (JDialog) w;
				}
			}
			Thread.sleep(50);
		}
		fail(dialogClass.getSimpleName() + " did not open");
		return null;
	}

	private static <C extends Component> C find(Container root, Class<C> type, Predicate<C> match) {
		for (Component c : root.getComponents()) {
			if (type.isInstance(c) && match.test(type.cast(c))) {
				return type.cast(c);
			}
			if (c instanceof Container container) {
				C found = find(container, type, match);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}
}
