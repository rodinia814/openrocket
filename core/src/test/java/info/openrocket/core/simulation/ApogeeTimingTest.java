package info.openrocket.core.simulation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import info.openrocket.core.document.OpenRocketDocument;
import info.openrocket.core.document.Simulation;
import info.openrocket.core.file.GeneralRocketLoader;
import info.openrocket.core.file.openrocket.ExampleFilesTest;
import info.openrocket.core.rocketcomponent.DeploymentConfiguration;
import info.openrocket.core.rocketcomponent.RecoveryDevice;
import info.openrocket.core.rocketcomponent.RocketComponent;
import info.openrocket.core.simulation.listeners.AbstractSimulationListener;

/**
 * Apogee is the instant the vertical velocity changes sign. The reference is the zero crossing of the vertical
 * velocity the simulation itself records, interpolated between samples, which does not depend on how the
 * simulation detects apogee. A recovery device set to deploy at apogee must be recorded at the instant its
 * deployment is applied.
 */
public class ApogeeTimingTest {
	private static final String FILE = "src/main/resources/datafiles/examples/A simple model rocket.ork";

	@BeforeAll
	public static void setUp() throws Exception {
		ExampleFilesTest.setUp();
	}

	@AfterAll
	public static void tearDown() {
		ExampleFilesTest.tearDown();
	}

	/** Simulation times at which deployment events were handled, i.e. the deployments applied. */
	private static class DeploymentRecorder extends AbstractSimulationListener {
		final List<Double> applied = new ArrayList<>();

		@Override
		public boolean handleFlightEvent(SimulationStatus status, FlightEvent event) {
			if (event.getType() == FlightEvent.Type.RECOVERY_DEVICE_DEPLOYMENT) {
				applied.add(status.getSimulationTime());
			}
			return true;
		}
	}

	private static FlightDataBranch simulate(double timeStep, DeploymentRecorder recorder) throws Exception {
		OpenRocketDocument doc = new GeneralRocketLoader(new File(FILE)).load();
		Simulation sim = doc.getSimulations().get(0);
		sim.getOptions().setTimeStep(timeStep);
		// Still air: turbulence is sampled at every step, so the flight itself would depend on the time step
		sim.getOptions().getAverageWindModel().setAverage(0);
		sim.getOptions().getAverageWindModel().setStandardDeviation(0);
		for (RocketComponent c : doc.getRocket()) {
			if (c instanceof RecoveryDevice) {
				DeploymentConfiguration deploy = ((RecoveryDevice) c).getDeploymentConfigurations()
						.get(sim.getFlightConfigurationId());
				deploy.setDeployEvent(DeploymentConfiguration.DeployEvent.APOGEE);
				deploy.setDeployDelay(0);
			}
		}
		if (recorder != null) {
			sim.simulate(recorder);
		} else {
			sim.simulate();
		}
		return sim.getSimulatedData().getBranch(0);
	}

	private static double apogeeEventTime(FlightDataBranch branch) {
		for (FlightEvent e : branch.getEvents()) {
			if (e.getType() == FlightEvent.Type.APOGEE) {
				return e.getTime();
			}
		}
		throw new AssertionError("no apogee event");
	}

	/** First downward zero crossing of the recorded vertical velocity, interpolated linearly. */
	private static double verticalVelocityZeroCrossing(FlightDataBranch branch) {
		List<Double> t = branch.get(FlightDataType.TYPE_TIME);
		List<Double> vz = branch.get(FlightDataType.TYPE_VELOCITY_Z);
		boolean ascending = false;
		for (int i = 1; i < t.size(); i++) {
			if (vz.get(i - 1) > 1) {
				ascending = true;
			}
			if (ascending && vz.get(i - 1) > 0 && vz.get(i) <= 0) {
				return t.get(i - 1) + (t.get(i) - t.get(i - 1)) * vz.get(i - 1) / (vz.get(i - 1) - vz.get(i));
			}
		}
		throw new AssertionError("no apogee in the flight data");
	}

	@ParameterizedTest
	@ValueSource(doubles = { 0.05, 0.01, 0.002 })
	public void testApogeeEventAtVerticalVelocityZero(double timeStep) throws Exception {
		FlightDataBranch branch = simulate(timeStep, null);
		assertEquals(verticalVelocityZeroCrossing(branch), apogeeEventTime(branch), 0.001);
	}

	@Test
	public void testApogeeTimeAndOptimumDelayIndependentOfTimeStep() throws Exception {
		FlightDataBranch coarse = simulate(0.05, null);
		FlightDataBranch fine = simulate(0.002, null);
		assertEquals(apogeeEventTime(fine), apogeeEventTime(coarse), 0.001, "apogee time");
		assertEquals(fine.getOptimumDelay(), coarse.getOptimumDelay(), 0.001, "optimum delay");
	}

	@ParameterizedTest
	@ValueSource(doubles = { 0.05, 0.01 })
	public void testDeploymentRecordedWhenApplied(double timeStep) throws Exception {
		DeploymentRecorder recorder = new DeploymentRecorder();
		FlightDataBranch branch = simulate(timeStep, recorder);
		List<Double> recorded = new ArrayList<>();
		for (FlightEvent e : branch.getEvents()) {
			if (e.getType() == FlightEvent.Type.RECOVERY_DEVICE_DEPLOYMENT) {
				recorded.add(e.getTime());
			}
		}
		assertTrue(!recorded.isEmpty());
		assertEquals(recorder.applied.size(), recorded.size());
		for (int i = 0; i < recorded.size(); i++) {
			assertEquals(recorder.applied.get(i), recorded.get(i), 1e-9);
			assertTrue(recorded.get(i) >= apogeeEventTime(branch));
		}
	}
}
