package info.openrocket.core.file.openrocket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Collections;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Module;
import com.google.inject.util.Modules;

import info.openrocket.core.ServicesForTesting;
import info.openrocket.core.database.ComponentPresetDao;
import info.openrocket.core.database.motor.MotorDatabase;
import info.openrocket.core.document.OpenRocketDocument;
import info.openrocket.core.document.OpenRocketDocumentFactory;
import info.openrocket.core.document.Simulation;
import info.openrocket.core.document.StorageOptions;
import info.openrocket.core.file.GeneralRocketLoader;
import info.openrocket.core.logging.ErrorSet;
import info.openrocket.core.logging.Warning;
import info.openrocket.core.logging.WarningSet;
import info.openrocket.core.plugin.PluginModule;
import info.openrocket.core.rocketcomponent.AxialStage;
import info.openrocket.core.rocketcomponent.BodyTube;
import info.openrocket.core.rocketcomponent.Parachute;
import info.openrocket.core.rocketcomponent.Rocket;
import info.openrocket.core.simulation.FlightData;
import info.openrocket.core.simulation.FlightDataBranch;
import info.openrocket.core.simulation.FlightDataType;
import info.openrocket.core.simulation.SimulationOptions;
import info.openrocket.core.startup.Application;

/**
 * Save/load round trips of simulation warnings.
 */
public class SimulationWarningsRoundTripTest {

	@BeforeAll
	public static void setup() {
		Module dbOverrides = new AbstractModule() {
			@Override
			protected void configure() {
				bind(ComponentPresetDao.class).toProvider(new OpenRocketSaverTest.EmptyComponentDbProvider());
				bind(MotorDatabase.class).toProvider(new OpenRocketSaverTest.MotorDbProvider());
			}
		};
		Application.setInjector(Guice.createInjector(
				Modules.override(new ServicesForTesting()).with(dbOverrides), new PluginModule()));
	}

	/**
	 * Deployment speed warnings must reload as the same warning type with their speed, so they are
	 * shown in the user's units, not as the text saved in the saving user's units (#2475).
	 */
	@Test
	public void testDeploymentWarningsSavedAndLoaded() throws Exception {
		Rocket rocket = new Rocket();
		AxialStage stage = new AxialStage();
		rocket.addChild(stage);
		BodyTube tube = new BodyTube(0.3, 0.025, 0.002);
		stage.addChild(tube);
		Parachute chute = new Parachute();
		tube.addChild(chute);
		rocket.enableEvents();
		OpenRocketDocument doc = OpenRocketDocumentFactory.createDocumentFromRocket(rocket);

		FlightDataBranch branch = new FlightDataBranch("Sustainer", FlightDataType.TYPE_TIME);
		branch.addPoint();
		branch.setValue(FlightDataType.TYPE_TIME, 0.0);
		branch.immute();
		FlightData flightData = new FlightData(branch);
		flightData.getWarningSet().add(new Warning.RecoveryHighSpeedDeployment(35.0, chute));
		flightData.getWarningSet().add(new Warning.HighSpeedMainDeployment(20.0, chute));
		flightData.getWarningSet().add(new Warning.LowSpeedMainDeployment(3.0, chute));
		flightData.getWarningSet().add(new Warning.LowSpeedDrogueDeployment(2.0, chute));

		Simulation sim = new Simulation(doc, rocket, Simulation.Status.UPTODATE, "warnings test",
				new SimulationOptions(), Collections.emptyList(), flightData);
		doc.addSimulation(sim);

		ByteArrayOutputStream out = new ByteArrayOutputStream();
		new OpenRocketSaver().save(out, doc, new StorageOptions(), new WarningSet(), new ErrorSet());
		OpenRocketDocument loaded = new GeneralRocketLoader((java.io.File) null)
				.load(new ByteArrayInputStream(out.toByteArray()), "warnings.ork");
		WarningSet loadedWarnings = loaded.getSimulations().get(0).getSimulatedData().getWarningSet();

		assertEquals(35.0, findWarning(loadedWarnings, Warning.RecoveryHighSpeedDeployment.class).getSpeed(), 1e-6);
		assertEquals(20.0, findWarning(loadedWarnings, Warning.HighSpeedMainDeployment.class).getSpeed(), 1e-6);
		assertEquals(3.0, findWarning(loadedWarnings, Warning.LowSpeedMainDeployment.class).getSpeed(), 1e-6);
		assertEquals(2.0, findWarning(loadedWarnings, Warning.LowSpeedDrogueDeployment.class).getSpeed(), 1e-6);
	}

	private static <T extends Warning> T findWarning(WarningSet warnings, Class<T> type) {
		for (Warning w : warnings) {
			if (type.isInstance(w)) {
				return type.cast(w);
			}
		}
		fail("No " + type.getSimpleName() + " in loaded warnings: " + warnings);
		return null;
	}
}
