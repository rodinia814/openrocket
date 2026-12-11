package info.openrocket.core.simulation;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import info.openrocket.core.document.OpenRocketDocument;
import info.openrocket.core.document.Simulation;
import info.openrocket.core.file.GeneralRocketLoader;
import info.openrocket.core.file.openrocket.ExampleFilesTest;
import info.openrocket.core.motor.ThrustCurveMotor;
import info.openrocket.core.simulation.exception.SimulationException;
import info.openrocket.core.simulation.listeners.AbstractSimulationListener;

/**
 * The simulation engine queues an event at every point of a motor's thrust curve so that integration
 * steps end exactly on the curve's corners. The thrust-curve times are relative to the motor's ignition,
 * so the steps must end at ignition time + curve time, for motors ignited at any time.
 */
public class ThrustCurveBreakpointStepTest {

	private static final String EXAMPLES = "src/main/resources/datafiles/examples/";

	@BeforeAll
	public static void setUp() throws Exception {
		ExampleFilesTest.setUp();
	}

	@AfterAll
	public static void tearDown() {
		ExampleFilesTest.tearDown();
	}

	/** Records, per flight data branch, every step boundary and every expected thrust-curve breakpoint. */
	private static class Recorder extends AbstractSimulationListener {
		final Map<String, List<Double>> stepTimes = new HashMap<>();
		final Map<String, List<Double>> breakpoints = new HashMap<>();
		final List<Double> ignitionTimes = new ArrayList<>();

		@Override
		public boolean preStep(SimulationStatus status) throws SimulationException {
			// A point at the ignition time itself is the start, not the end, of a step
			stepTimes.computeIfAbsent(status.getFlightDataBranch().getName(), k -> new ArrayList<>())
					.add(status.getSimulationTime());
			return true;
		}

		@Override
		public void postStep(SimulationStatus status) throws SimulationException {
			stepTimes.computeIfAbsent(status.getFlightDataBranch().getName(), k -> new ArrayList<>())
					.add(status.getSimulationTime());
		}

		@Override
		public boolean handleFlightEvent(SimulationStatus status, FlightEvent event) throws SimulationException {
			if (event.getType() == FlightEvent.Type.IGNITION && event.getData() instanceof MotorClusterState state
					&& state.getMotor() instanceof ThrustCurveMotor motor) {
				ignitionTimes.add(event.getTime());
				List<Double> list = breakpoints.computeIfAbsent(status.getFlightDataBranch().getName(),
						k -> new ArrayList<>());
				for (double t : motor.getTimePoints()) {
					list.add(event.getTime() + t);
				}
			}
			return true;
		}

		@Override
		public boolean isSystemListener() {
			return true;
		}
	}

	@ParameterizedTest
	@CsvSource({
			"A simple model rocket.ork, 0.05, RK4",
			"Two stage high power rocket.ork, 0.05, RK4",
			"Two stage high power rocket.ork, 0.01, RK4",
			"Two stage high power rocket.ork, 0.05, RK6",
			"Three stage low power rocket.ork, 0.05, RK4",
			"Airstart timing.ork, 0.05, RK4" })
	public void testStepsEndOnEveryThrustCurvePoint(String exampleFile, double timeStep,
			SimulationStepperMethod stepper) throws Exception {
		OpenRocketDocument doc = new GeneralRocketLoader(new File(EXAMPLES + exampleFile)).load();
		Simulation sim = doc.getSimulations().get(0);
		sim.getOptions().setRandomSeed(42);
		sim.getOptions().setTimeStep(timeStep);
		sim.getOptions().setSimulationStepperMethodChoice(stepper);

		Recorder recorder = new Recorder();
		sim.simulate(recorder);

		assertFalse(recorder.ignitionTimes.isEmpty(), "no motor ignition recorded");
		for (Map.Entry<String, List<Double>> e : recorder.breakpoints.entrySet()) {
			List<Double> steps = recorder.stepTimes.get(e.getKey());
			for (double breakpoint : e.getValue()) {
				boolean found = false;
				for (double t : steps) {
					if (Math.abs(t - breakpoint) < 1e-9) {
						found = true;
						break;
					}
				}
				double before = Double.NEGATIVE_INFINITY, after = Double.POSITIVE_INFINITY;
				for (double t : steps) {
					if (t < breakpoint) before = Math.max(before, t);
					else after = Math.min(after, t);
				}
				// The stepper never takes a step shorter than the user time step / 20, accepting that an event
				// closer than that to the previous step boundary is not hit exactly
				// (AbstractRKSimulationStepper.selectTimeStep).
				boolean withinMinimumStep = breakpoint - before < timeStep / 20 + 1e-9;
				assertTrue(found || withinMinimumStep, "[nearest boundaries " + before + ", " + after + "] " + exampleFile + ", branch " + e.getKey() + ": no step boundary at thrust-curve point t="
						+ breakpoint + " (ignitions at " + recorder.ignitionTimes + ")");
			}
		}
	}
}
