package info.openrocket.core.masscalc;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import info.openrocket.core.rocketcomponent.AxialStage;
import info.openrocket.core.rocketcomponent.BodyTube;
import info.openrocket.core.rocketcomponent.FlightConfiguration;
import info.openrocket.core.rocketcomponent.MassComponent;
import info.openrocket.core.rocketcomponent.Rocket;
import info.openrocket.core.rocketcomponent.position.AxialMethod;
import info.openrocket.core.util.BaseTestCase;

/**
 * The rocket's moment of inertia about its CG has separate Iyy and Izz: a mass at a lateral distance d along y
 * adds m*d^2 (about the shifted CG, m*d^2*M/(M+m)) to Izz and nothing to Iyy, and along z the other way round.
 * The reference comes from the same rocket with the mass on the axis, by the parallel-axis theorem.
 */
public class TransverseInertiaTest extends BaseTestCase {
	private static final double EPS = 1e-12;
	private static final double PAYLOAD = 0.05;
	private static final double OFFSET = 0.008;

	private static RigidBody build(double radialPosition, double direction) {
		Rocket rocket = new Rocket();
		AxialStage stage = new AxialStage();
		rocket.addChild(stage);
		BodyTube body = new BodyTube(0.4, 0.02, 0.001);
		stage.addChild(body);
		MassComponent payload = new MassComponent(0.03, 0.005, PAYLOAD);
		payload.setAxialMethod(AxialMethod.TOP);
		payload.setAxialOffset(0.1);
		payload.setRadialPosition(radialPosition);
		payload.setRadialDirection(direction);
		body.addChild(payload);
		rocket.enableEvents();
		FlightConfiguration config = rocket.getSelectedConfiguration();
		config.setAllStages();
		return MassCalculator.calculateStructure(config);
	}

	@Test
	public void testAxisymmetricRocketHasEqualTransverseInertias() {
		RigidBody centred = build(0, 0);
		assertEquals(centred.getIyy(), centred.getIzz(), EPS);
	}

	/** Off-axis along y: Izz gains the parallel-axis term about the (shifted) rocket CG, Iyy is unchanged. */
	@Test
	public void testPayloadAlongYAddsToIzzOnly() {
		RigidBody centred = build(0, 0);
		RigidBody offset = build(OFFSET, 0);
		final double total = centred.getMass();
		// Distance of the payload from the new CG times its mass, plus the rest's distance times its mass
		final double term = PAYLOAD * (total - PAYLOAD) / total * OFFSET * OFFSET;
		assertEquals(centred.getIyy(), offset.getIyy(), EPS, "Iyy");
		assertEquals(centred.getIzz() + term, offset.getIzz(), EPS, "Izz");
		assertEquals(centred.getIxx() + term, offset.getIxx(), EPS, "Ixx");
	}

	/** Off-axis along z: the same with Iyy and Izz exchanged. */
	@Test
	public void testPayloadAlongZAddsToIyyOnly() {
		RigidBody alongY = build(OFFSET, 0);
		RigidBody alongZ = build(OFFSET, Math.PI / 2);
		assertEquals(alongY.getIyy(), alongZ.getIzz(), EPS);
		assertEquals(alongY.getIzz(), alongZ.getIyy(), EPS);
		assertEquals(alongY.getIxx(), alongZ.getIxx(), EPS);
	}

	/**
	 * The single transverse inertia used for pitch and yaw is the mean of Iyy and Izz, so it does not depend on
	 * the direction of an off-axis mass; it used to be Iyy alone.
	 */
	@Test
	public void testSingleTransverseInertiaIndependentOfAzimuth() {
		RigidBody centred = build(0, 0);
		final double total = centred.getMass();
		final double term = PAYLOAD * (total - PAYLOAD) / total * OFFSET * OFFSET;
		for (double direction : new double[] { 0, 0.7, Math.PI / 2, 2.5 }) {
			RigidBody offset = build(OFFSET, direction);
			assertEquals((offset.getIyy() + offset.getIzz()) / 2, offset.getLongitudinalInertia(), EPS);
			assertEquals(centred.getLongitudinalInertia() + term / 2, offset.getLongitudinalInertia(), EPS,
					"direction " + direction);
		}
	}
}
