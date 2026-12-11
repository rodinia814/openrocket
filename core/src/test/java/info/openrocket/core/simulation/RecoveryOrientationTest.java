package info.openrocket.core.simulation;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import info.openrocket.core.document.OpenRocketDocument;
import info.openrocket.core.document.Simulation;
import info.openrocket.core.file.GeneralRocketLoader;
import info.openrocket.core.file.openrocket.ExampleFilesTest;

/**
 * Under a recovery device the simulation does not integrate the rocket's attitude (its rates are recorded as
 * unknown, NaN). The orientation angles and the body-frame accelerations, which depend on the attitude, must then
 * be unknown too, not the last attitude repeated as if it were still valid. Before deployment they are known.
 */
public class RecoveryOrientationTest {
	private static final FlightDataType[] ATTITUDE_DEPENDENT = { FlightDataType.TYPE_ORIENTATION_THETA,
			FlightDataType.TYPE_ORIENTATION_PHI, FlightDataType.TYPE_ACCELERATION_BODYX,
			FlightDataType.TYPE_ACCELERATION_BODYY, FlightDataType.TYPE_ACCELERATION_BODYZ };

	@BeforeAll
	public static void setUp() throws Exception {
		ExampleFilesTest.setUp();
	}

	@AfterAll
	public static void tearDown() {
		ExampleFilesTest.tearDown();
	}

	@Test
	public void testAttitudeUnknownUnderParachute() throws Exception {
		OpenRocketDocument doc = new GeneralRocketLoader(
				new File("src/main/resources/datafiles/examples/A simple model rocket.ork")).load();
		Simulation sim = doc.getSimulations().get(0);
		sim.simulate();
		FlightDataBranch branch = sim.getSimulatedData().getBranch(0);

		double deployment = Double.NaN;
		for (FlightEvent e : branch.getEvents()) {
			if (e.getType() == FlightEvent.Type.RECOVERY_DEVICE_DEPLOYMENT) {
				deployment = e.getTime();
				break;
			}
		}
		assertTrue(!Double.isNaN(deployment), "the example deploys a parachute");

		List<Double> time = branch.get(FlightDataType.TYPE_TIME);
		List<Double> pitchRate = branch.get(FlightDataType.TYPE_PITCH_RATE);
		int known = 0, unknown = 0;
		for (int i = 0; i < time.size(); i++) {
			// rows written by the recovery stepper are those whose rates are unknown
			boolean recovery = time.get(i) > deployment && Double.isNaN(pitchRate.get(i));
			boolean ascent = time.get(i) > 0.5 && time.get(i) < deployment - 0.5;
			for (FlightDataType type : ATTITUDE_DEPENDENT) {
				double value = branch.get(type).get(i);
				if (recovery) {
					assertTrue(Double.isNaN(value), type.getName() + " at t=" + time.get(i) + " is " + value);
				} else if (ascent) {
					assertTrue(Double.isFinite(value), type.getName() + " at t=" + time.get(i));
				}
			}
			unknown += recovery ? 1 : 0;
			known += ascent ? 1 : 0;
		}
		assertTrue(unknown > 10 && known > 10, "descent rows " + unknown + ", ascent rows " + known);
	}
}
