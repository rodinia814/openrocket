package info.openrocket.swing.gui.figure3d.animation;

import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.ParameterizedTest;
import info.openrocket.core.simulation.FlightDataBranch;
import info.openrocket.core.simulation.FlightDataType;
import info.openrocket.swing.gui.figure3d.constants.RenderingConstants;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AnimationTest {
	private static final float EPSILON = 1.0e-4f;

	@Test
	void convertsSimulationAxesAndWorldScale() {
		Vector3f position = SimToWorld.toEngine(2.0f, 3.0f, 4.0f);

		assertEquals(2.0f * RenderingConstants.WORLD_SCALE, position.x, EPSILON);
		assertEquals(4.0f * RenderingConstants.WORLD_SCALE, position.y, EPSILON);
		assertEquals(-3.0f * RenderingConstants.WORLD_SCALE, position.z, EPSILON);
	}

	@Test
	void playbackClockAppliesRateAndClampsAtBothEnds() {
		PlaybackClock clock = new PlaybackClock(2.0, 5.0);
		clock.setRate(2.0);
		clock.update(2.0);
		assertEquals(5.0, clock.getTime());

		clock.setRate(-3.0);
		clock.update(2.0);
		assertEquals(2.0, clock.getTime());

		clock.setTime(4.0);
		assertEquals(4.0, clock.getTime());
	}

	@Test
	void flightPoseInterpolatesPositionAndExplicitOrientation() {
		FlightDataBranch branch = new FlightDataBranch("flight",
				FlightDataType.TYPE_TIME,
				FlightDataType.TYPE_POSITION_X,
				FlightDataType.TYPE_POSITION_Y,
				FlightDataType.TYPE_ALTITUDE,
				FlightDataType.TYPE_ORIENTATION_THETA,
				FlightDataType.TYPE_ORIENTATION_PHI);
		// theta is the elevation and phi the bearing from north, as SimulationStatus records them: (pi/2, 0) is
		// straight up, (0, 0) horizontal towards north
		addPoint(branch, 0.0, 0.0, 0.0, 10.0, Math.PI / 2.0, 0.0);
		addPoint(branch, 1.0, 2.0, 4.0, 20.0, 0.0, 0.0);

		FlightPoseProvider provider = FlightPoseProvider.fromFlightDataBranch(branch);
		Vector3f midpoint = provider.getPosition(0.5);
		assertEquals(20.0f, midpoint.x, EPSILON);
		assertEquals(300.0f, midpoint.y, EPSILON);
		assertEquals(-40.0f, midpoint.z, EPSILON);

		Vector3f up = provider.getOrientation(0.0).transform(new Vector3f(0.0f, 1.0f, 0.0f));
		assertEquals(0.0f, up.x, EPSILON);
		assertEquals(1.0f, up.y, EPSILON);
		assertEquals(0.0f, up.z, EPSILON);

		// north is -Z in the engine
		Vector3f north = provider.getOrientation(1.0).transform(new Vector3f(0.0f, 1.0f, 0.0f));
		assertEquals(0.0f, north.x, EPSILON);
		assertEquals(0.0f, north.y, EPSILON);
		assertEquals(-1.0f, north.z, EPSILON);
	}

	/**
	 * The orientation columns are computed in SimulationStatus from the rocket axis c = (east, north, up) as
	 * theta = atan2(c_up, hypot(c_east, c_north)) and phi = atan2(c_east, c_north). The animation must point the
	 * rocket along c, in engine axes (east, up, -north).
	 */
	@ParameterizedTest
	@CsvSource({ "0, 0, 1", "0.17, 0, 0.98", "0, 0.5, 0.86", "-0.3, -0.4, 0.86", "0.6, -0.2, -0.77", "1, 0, 0" })
	void flightPoseOrientationFollowsRecordedAxis(double cEast, double cNorth, double cUp) {
		double len = Math.sqrt(cEast * cEast + cNorth * cNorth + cUp * cUp);
		double e = cEast / len, n = cNorth / len, u = cUp / len;
		FlightDataBranch branch = new FlightDataBranch("flight",
				FlightDataType.TYPE_TIME,
				FlightDataType.TYPE_POSITION_X,
				FlightDataType.TYPE_POSITION_Y,
				FlightDataType.TYPE_ALTITUDE,
				FlightDataType.TYPE_ORIENTATION_THETA,
				FlightDataType.TYPE_ORIENTATION_PHI);
		double theta = Math.atan2(u, Math.hypot(e, n));
		double phi = (Math.atan2(e, n) + 2 * Math.PI) % (2 * Math.PI);
		addPoint(branch, 0.0, 0.0, 0.0, 0.0, theta, phi);

		Vector3f direction = FlightPoseProvider.fromFlightDataBranch(branch).getOrientation(0.0)
				.transform(new Vector3f(0.0f, 1.0f, 0.0f));
		assertEquals((float) e, direction.x, EPSILON);
		assertEquals((float) u, direction.y, EPSILON);
		assertEquals((float) -n, direction.z, EPSILON);
	}

	/** Where the attitude is not simulated (NaN, under a parachute) the rocket is drawn along its velocity. */
	@Test
	void flightPoseFacesVelocityWhereAttitudeUnknown() {
		FlightDataBranch branch = new FlightDataBranch("flight",
				FlightDataType.TYPE_TIME,
				FlightDataType.TYPE_POSITION_X,
				FlightDataType.TYPE_POSITION_Y,
				FlightDataType.TYPE_ALTITUDE,
				FlightDataType.TYPE_ORIENTATION_THETA,
				FlightDataType.TYPE_ORIENTATION_PHI);
		// falling straight down
		addPoint(branch, 0.0, 0.0, 0.0, 100.0, Double.NaN, Double.NaN);
		addPoint(branch, 1.0, 0.0, 0.0, 95.0, Double.NaN, Double.NaN);

		Vector3f direction = FlightPoseProvider.fromFlightDataBranch(branch).getOrientation(0.5)
				.transform(new Vector3f(0.0f, 1.0f, 0.0f));
		assertEquals(0.0f, direction.x, EPSILON);
		assertEquals(-1.0f, direction.y, EPSILON);
		assertEquals(0.0f, direction.z, EPSILON);
	}

	@Test
	void flightPoseSupportsPolarLateralPositionFallback() {
		FlightDataBranch branch = new FlightDataBranch("flight",
				FlightDataType.TYPE_TIME,
				FlightDataType.TYPE_POSITION_XY,
				FlightDataType.TYPE_POSITION_DIRECTION,
				FlightDataType.TYPE_ALTITUDE);
		branch.addPoint();
		branch.setValue(FlightDataType.TYPE_TIME, 0.0);
		branch.setValue(FlightDataType.TYPE_POSITION_XY, 2.0);
		// SimulationStatus records the direction as atan2(east, north): pi/2 is due east
		branch.setValue(FlightDataType.TYPE_POSITION_DIRECTION, Math.PI / 2.0);
		branch.setValue(FlightDataType.TYPE_ALTITUDE, 3.0);

		Vector3f position = FlightPoseProvider.fromFlightDataBranch(branch).getPosition(0.0);
		assertEquals(40.0f, position.x, EPSILON);
		assertEquals(60.0f, position.y, EPSILON);
		assertEquals(0.0f, position.z, EPSILON);
	}

	@Test
	void flightPoseRejectsMissingLateralPosition() {
		FlightDataBranch branch = new FlightDataBranch("flight",
				FlightDataType.TYPE_TIME, FlightDataType.TYPE_ALTITUDE);
		branch.addPoint();
		branch.setValue(FlightDataType.TYPE_TIME, 0.0);
		branch.setValue(FlightDataType.TYPE_ALTITUDE, 3.0);

		assertThrows(IllegalArgumentException.class,
				() -> FlightPoseProvider.fromFlightDataBranch(branch));
	}

	private static void addPoint(FlightDataBranch branch, double time, double east, double north,
			double altitude, double theta, double phi) {
		branch.addPoint();
		branch.setValue(FlightDataType.TYPE_TIME, time);
		branch.setValue(FlightDataType.TYPE_POSITION_X, east);
		branch.setValue(FlightDataType.TYPE_POSITION_Y, north);
		branch.setValue(FlightDataType.TYPE_ALTITUDE, altitude);
		branch.setValue(FlightDataType.TYPE_ORIENTATION_THETA, theta);
		branch.setValue(FlightDataType.TYPE_ORIENTATION_PHI, phi);
	}
}
