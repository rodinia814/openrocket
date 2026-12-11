package info.openrocket.core.simulation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import info.openrocket.core.document.OpenRocketDocument;
import info.openrocket.core.document.Simulation;
import info.openrocket.core.file.GeneralRocketLoader;
import info.openrocket.core.file.openrocket.ExampleFilesTest;
import info.openrocket.core.rocketcomponent.DeploymentConfiguration;
import info.openrocket.core.rocketcomponent.RecoveryDevice;
import info.openrocket.core.rocketcomponent.RocketComponent;
import info.openrocket.core.util.MathUtil;

/**
 * A recovery device set to deploy at an altitude must deploy there, whatever the integration step: the
 * deployment altitude is a setting of the flight computer, not a property of the integrator. The reference is
 * the altitude the simulation itself records at the deployment, interpolated from its flight data. Uses the
 * "Dual parachute deployment" example (drogue at apogee, main at 152.4 m) in still air.
 */
public class AltitudeDeploymentTest {
	private static final String FILE = "src/main/resources/datafiles/examples/Dual parachute deployment.ork";

	@BeforeAll
	public static void setUp() throws Exception {
		ExampleFilesTest.setUp();
	}

	@AfterAll
	public static void tearDown() {
		ExampleFilesTest.tearDown();
	}

	private static Simulation load(double timeStep, double mainAltitude) throws Exception {
		return load(FILE, timeStep, mainAltitude);
	}

	private static Simulation load(String file, double timeStep, double mainAltitude) throws Exception {
		return load(file, timeStep, mainAltitude, true);
	}

	private static Simulation load(String file, double timeStep, double mainAltitude, boolean drogue)
			throws Exception {
		OpenRocketDocument doc = new GeneralRocketLoader(new File(file)).load();
		Simulation sim = doc.getSimulations().get(0);
		sim.getOptions().setTimeStep(timeStep);
		sim.getOptions().getAverageWindModel().setAverage(0);
		sim.getOptions().getAverageWindModel().setStandardDeviation(0);
		if (!Double.isNaN(mainAltitude)) {
			DeploymentConfiguration main = mainDeployment(sim);
			main.setDeployAltitude(mainAltitude);
		}
		if (!drogue) {
			for (RocketComponent c : sim.getRocket()) {
				if (c instanceof RecoveryDevice) {
					DeploymentConfiguration d = ((RecoveryDevice) c).getDeploymentConfigurations()
							.get(sim.getFlightConfigurationId());
					if (d.getDeployEvent() == DeploymentConfiguration.DeployEvent.APOGEE) {
						d.setDeployEvent(DeploymentConfiguration.DeployEvent.NEVER);
					}
				}
			}
		}
		return sim;
	}

	private static DeploymentConfiguration mainDeployment(Simulation sim) {
		for (RocketComponent c : sim.getRocket()) {
			if (c instanceof RecoveryDevice) {
				DeploymentConfiguration d = ((RecoveryDevice) c).getDeploymentConfigurations()
						.get(sim.getFlightConfigurationId());
				if (d.getDeployEvent() == DeploymentConfiguration.DeployEvent.ALTITUDE) {
					return d;
				}
			}
		}
		throw new AssertionError("no altitude deployment in the example");
	}

	/** Altitude at the (last) recorded deployment, interpolated from the flight data. */
	private static double altitudeAtMainDeployment(FlightDataBranch branch) {
		double t = Double.NaN;
		for (FlightEvent e : branch.getEvents()) {
			if (e.getType() == FlightEvent.Type.RECOVERY_DEVICE_DEPLOYMENT) {
				t = e.getTime();
			}
		}
		assertTrue(!Double.isNaN(t), "no deployment recorded");
		List<Double> time = branch.get(FlightDataType.TYPE_TIME);
		List<Double> altitude = branch.get(FlightDataType.TYPE_ALTITUDE);
		return MathUtil.interpolate(time, altitude, t);
	}

	@ParameterizedTest
	@CsvSource({ "0.05, NaN", "0.01, NaN", "0.05, 100", "0.05, 250", "0.002, 152.4" })
	public void testMainDeploysAtItsAltitude(double timeStep, double mainAltitude) throws Exception {
		Simulation sim = load(timeStep, mainAltitude);
		final double setting = mainDeployment(sim).getDeployAltitude();
		sim.simulate();
		// 0.1 m: the deployment is applied 1 ms after the crossing, at a drogue descent rate of tens of m/s
		assertEquals(setting, altitudeAtMainDeployment(sim.getSimulatedData().getBranch(0)), 0.1);
	}

	/**
	 * Without a drogue the rocket falls on the 6-DOF stepper until the main opens, so that stepper must also end
	 * a step at the deployment altitude.
	 */
	@ParameterizedTest
	@ValueSource(doubles = { 0.05, 0.01 })
	public void testMainWithoutDrogueDeploysAtItsAltitude(double timeStep) throws Exception {
		Simulation sim = load(FILE, timeStep, Double.NaN, false);
		final double setting = mainDeployment(sim).getDeployAltitude();
		sim.simulate();
		assertEquals(setting, altitudeAtMainDeployment(sim.getSimulatedData().getBranch(0)), 0.1);
	}

	/** With the main opening at its altitude, the descent no longer depends on the time step. */
	@Test
	public void testLandingIndependentOfTimeStep() throws Exception {
		Simulation coarse = load(0.05, Double.NaN);
		coarse.simulate();
		Simulation fine = load(0.005, Double.NaN);
		fine.simulate();
		assertEquals(fine.getSimulatedData().getBranch(0).getLast(FlightDataType.TYPE_TIME),
				coarse.getSimulatedData().getBranch(0).getLast(FlightDataType.TYPE_TIME), 0.1, "flight time");
	}

	/** The altitude-deployment setting is read for each pending device; a device already deployed is ignored. */
	@ParameterizedTest
	@ValueSource(doubles = { 0.05 })
	public void testDrogueStillDeploysAtApogee(double timeStep) throws Exception {
		Simulation sim = load(timeStep, Double.NaN);
		sim.simulate();
		int deployments = 0;
		for (FlightEvent e : sim.getSimulatedData().getBranch(0).getEvents()) {
			if (e.getType() == FlightEvent.Type.RECOVERY_DEVICE_DEPLOYMENT) {
				deployments++;
			}
		}
		assertEquals(2, deployments);
	}
}
