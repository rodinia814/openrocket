package info.openrocket.core.simulation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import info.openrocket.core.document.OpenRocketDocument;
import info.openrocket.core.document.Simulation;
import info.openrocket.core.file.GeneralRocketLoader;
import info.openrocket.core.file.openrocket.ExampleFilesTest;
import info.openrocket.core.util.MathUtil;

/**
 * The launch guide is cleared when the rocket has travelled along it until the lug or button that releases it leaves.
 * The recorded clearance
 * (the LAUNCHROD event, and the "velocity off rod" interpolated at its time) must be at that instant, not at the
 * end of the step that passed it. The references are the distance travelled, from the simulation's own recorded
 * position, and the same flight computed with a much smaller time step.
 */
public class LaunchGuideClearanceTest {
	/**
	 * By hand from A simple model rocket.ork: the fin tips end at 0.4 - 0.0508 + 0.0254 + 0.0508 = 0.4254 m, and the
	 * 0.035 m lug, centered on the body tube (0.1 to 0.4 m), at 0.2675 m.
	 */
	private static final double SIMPLE_LUG = 0.4254 - 0.2675;
	/**
	 * By hand from Two stage high power rocket.ork: the second button from the bottom is the booster's upper one,
	 * centered 0.0762 / 2 + 0.02794 = 0.06604 m down a 0.0762 + 0.381 + 0.1778 = 0.635 m long booster, and 0.0097 m
	 * across.
	 */
	private static final double TWO_STAGE_BUTTON = 0.635 - 0.06604 - 0.0097 / 2;

	private static final String DIR = "src/main/resources/datafiles/examples/";

	@BeforeAll
	public static void setUp() throws Exception {
		ExampleFilesTest.setUp();
	}

	@AfterAll
	public static void tearDown() {
		ExampleFilesTest.tearDown();
	}

	private static Simulation simulate(String file, double timeStep, double rodLength) throws Exception {
		return simulate(file, timeStep, rodLength, 0);
	}

	private static Simulation simulate(String file, double timeStep, double rodLength, double rodAngle)
			throws Exception {
		OpenRocketDocument doc = new GeneralRocketLoader(new File(DIR + file)).load();
		Simulation sim = doc.getSimulations().get(0);
		sim.getOptions().setTimeStep(timeStep);
		sim.getOptions().setLaunchRodLength(rodLength);
		sim.getOptions().setLaunchRodAngle(rodAngle);
		sim.getOptions().getAverageWindModel().setAverage(0);
		sim.getOptions().getAverageWindModel().setStandardDeviation(0);
		sim.simulate();
		return sim;
	}

	private static double clearanceTime(FlightDataBranch branch) {
		for (FlightEvent e : branch.getEvents()) {
			if (e.getType() == FlightEvent.Type.LAUNCHROD) {
				return e.getTime();
			}
		}
		throw new AssertionError("no launch guide clearance");
	}

	/** Distance from the launch point at time t, along the straight guide, from the recorded position. */
	private static double distanceTravelled(FlightDataBranch branch, double t) {
		List<Double> time = branch.get(FlightDataType.TYPE_TIME);
		double z = MathUtil.interpolate(time, branch.get(FlightDataType.TYPE_ALTITUDE), t);
		double xy = MathUtil.interpolate(time, branch.get(FlightDataType.TYPE_POSITION_XY), t);
		return Math.hypot(z, xy);
	}

	@ParameterizedTest
	@CsvSource({ "A simple model rocket.ork, 0.05, 1.0", "A simple model rocket.ork, 0.01, 1.0",
			"A simple model rocket.ork, 0.05, 2.5", "Two stage high power rocket.ork, 0.05, 1.5" })
	public void testClearanceWhenGuidedLengthTravelled(String file, double timeStep, double rodLength)
			throws Exception {
		double guided = rodLength - (file.startsWith("Two") ? TWO_STAGE_BUTTON : SIMPLE_LUG);
		FlightDataBranch branch = simulate(file, timeStep, rodLength).getSimulatedData().getBranch(0);
		// 1 mm: the recorded position is interpolated linearly between the short on-guide steps
		assertEquals(guided, distanceTravelled(branch, clearanceTime(branch)), 0.001);
	}

	/** On a tilted guide the distance travelled is along the guide, not the altitude gained. */
	@ParameterizedTest
	@CsvSource({ "0.05, 1.0, 0.2", "0.05, 2.0, 0.5" })
	public void testClearanceOnTiltedGuide(double timeStep, double rodLength, double rodAngle) throws Exception {
		FlightDataBranch branch = simulate("A simple model rocket.ork", timeStep, rodLength, rodAngle)
				.getSimulatedData().getBranch(0);
		assertEquals(rodLength - SIMPLE_LUG, distanceTravelled(branch, clearanceTime(branch)), 0.001);
	}

	@ParameterizedTest
	@CsvSource({ "A simple model rocket.ork, 1.0", "Two stage high power rocket.ork, 1.5" })
	public void testVelocityOffGuideIndependentOfTimeStep(String file, double rodLength) throws Exception {
		double coarse = simulate(file, 0.05, rodLength).getSimulatedData().getLaunchRodVelocity();
		double fine = simulate(file, 0.0005, rodLength).getSimulatedData().getLaunchRodVelocity();
		assertEquals(fine, coarse, 0.002 * fine);
	}
}
