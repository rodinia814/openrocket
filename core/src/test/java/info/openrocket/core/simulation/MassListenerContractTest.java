package info.openrocket.core.simulation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import info.openrocket.core.document.OpenRocketDocument;
import info.openrocket.core.document.Simulation;
import info.openrocket.core.file.GeneralRocketLoader;
import info.openrocket.core.file.openrocket.ExampleFilesTest;
import info.openrocket.core.logging.Warning;
import info.openrocket.core.masscalc.RigidBody;
import info.openrocket.core.simulation.listeners.AbstractSimulationListener;
import info.openrocket.core.util.Coordinate;

/**
 * The mass listener hooks, as the user guide documents them: they are called twice for each mass evaluation, once
 * for the rocket's structure and once for its motors, and the simulation uses the sum of the two results. A listener
 * that changes the simulation is reported once per simulation, in the log and as a warning.
 */
public class MassListenerContractTest {
	private static final String FILE = "src/main/resources/datafiles/examples/A simple model rocket.ork";

	private PrintStream originalOut;
	private ByteArrayOutputStream captured;

	@BeforeAll
	public static void setUp() throws Exception {
		ExampleFilesTest.setUp();
	}

	@AfterAll
	public static void tearDown() {
		ExampleFilesTest.tearDown();
	}

	/** The test logging configuration writes to the console, which writes through System.out. */
	@BeforeEach
	public void captureLog() {
		originalOut = System.out;
		captured = new ByteArrayOutputStream();
		System.setOut(new PrintStream(captured, true, StandardCharsets.UTF_8));
	}

	@AfterEach
	public void restoreLog() {
		System.setOut(originalOut);
	}

	/**
	 * Replaces every mass calculation with a 1 kg point mass at the origin and counts the calls (in static fields:
	 * the simulation runs a clone of each listener).
	 */
	private static class FixedMass extends AbstractSimulationListener {
		static int preCalls = 0;
		static int postCalls = 0;

		@Override
		public RigidBody preMassCalculation(SimulationStatus status) {
			preCalls++;
			return new RigidBody(new Coordinate(0, 0, 0, 1.0), 0.01, 0.01, 0.01);
		}

		@Override
		public RigidBody postMassCalculation(SimulationStatus status, RigidBody mass) {
			postCalls++;
			return null;
		}
	}

	private static Simulation simulate(FixedMass listener) throws Exception {
		OpenRocketDocument doc = new GeneralRocketLoader(new File(FILE)).load();
		Simulation sim = doc.getSimulations().get(0);
		sim.simulate(listener);
		return sim;
	}

	@Test
	public void testPreHookResultIsUsedForStructureAndMotorsAndSummed() throws Exception {
		FixedMass.preCalls = 0;
		FixedMass.postCalls = 0;
		Simulation sim = simulate(new FixedMass());
		// a pre-hook result skips the computation and the post-hook
		assertEquals(0, FixedMass.postCalls);
		assertTrue(FixedMass.preCalls > 0 && FixedMass.preCalls % 2 == 0, "calls: " + FixedMass.preCalls);
		FlightDataBranch branch = sim.getSimulatedData().getBranch(0);
		assertEquals(2.0, branch.get(FlightDataType.TYPE_MASS).get(1), 1e-12,
				"structure and motors each 1 kg");
	}

	@Test
	public void testListenerEffectReportedOncePerSimulation() throws Exception {
		Simulation sim = simulate(new FixedMass());
		String log = captured.toString(StandardCharsets.UTF_8);
		assertTrue(log.contains("Starting simulation"), "the log is captured");
		long lines = log.lines().filter(l -> l.contains("affected the simulation")).count();
		assertEquals(1, lines);
		assertTrue(sim.getSimulatedWarnings().contains(Warning.LISTENERS_AFFECTED));
	}
}
