package info.openrocket.core.masscalc;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import info.openrocket.core.rocketcomponent.AxialStage;
import info.openrocket.core.rocketcomponent.BodyTube;
import info.openrocket.core.rocketcomponent.FlightConfiguration;
import info.openrocket.core.rocketcomponent.MassComponent;
import info.openrocket.core.rocketcomponent.NoseCone;
import info.openrocket.core.rocketcomponent.Rocket;
import info.openrocket.core.rocketcomponent.Transition;
import info.openrocket.core.rocketcomponent.position.AxialMethod;
import info.openrocket.core.util.BaseTestCase;
import info.openrocket.core.util.Coordinate;

/**
 * Mass and CG overrides covering all subcomponents describe a measured subassembly: its total mass and its
 * centre of gravity. Their effect is checked against configurations with the same physical meaning that need
 * no override, so the expected values do not come from the override code itself.
 */
public class MassOverrideConsistencyTest extends BaseTestCase {

	private static final double EPS = 1e-9;
	private static final double NOSE_LENGTH = 0.2;

	private Rocket rocket;
	private AxialStage stage;
	private NoseCone nose;
	private BodyTube tube;
	private MassComponent payload;
	private FlightConfiguration config;

	/** Nose cone, then a body tube carrying a 1 kg mass component near its aft end. */
	private void build() {
		build(true, true);
	}

	private void build(boolean withNose, boolean withTube) {
		rocket = new Rocket();
		stage = new AxialStage();
		rocket.addChild(stage);
		config = rocket.getEmptyConfiguration();
		config.setAllStages();
		rocket.enableEvents();

		if (withNose) {
			nose = new NoseCone(Transition.Shape.OGIVE, NOSE_LENGTH, 0.025);
			stage.addChild(nose);
		}
		if (withTube) {
			tube = new BodyTube(1.0, 0.025, 0.002);
			stage.addChild(tube);

			payload = new MassComponent(0.04, 0.02, 1.0);
			payload.setAxialMethod(AxialMethod.TOP);
			payload.setAxialOffset(0.88);
			tube.addChild(payload);
		}
	}

	/**
	 * Reference mass properties of two bodies on the rocket axis, the second moved aft by dx, combined with
	 * the parallel-axis theorem.
	 */
	private static RigidBody combine(RigidBody a, RigidBody b, double dx) {
		double m = a.getMass() + b.getMass();
		double xa = a.getCM().getX();
		double xb = b.getCM().getX() + dx;
		double x = (a.getMass() * xa + b.getMass() * xb) / m;
		double ixx = a.getRotationalInertia() + b.getRotationalInertia();
		double iyy = a.getLongitudinalInertia() + a.getMass() * (xa - x) * (xa - x)
				+ b.getLongitudinalInertia() + b.getMass() * (xb - x) * (xb - x);
		return new RigidBody(new Coordinate(x, 0, 0, m), ixx, iyy, iyy);
	}

	/** Mass properties of the nose cone alone. */
	private RigidBody noseOnly() {
		build(true, false);
		return structure();
	}

	private RigidBody structure() {
		return MassCalculator.calculateStructure(config);
	}

	private static void assertSameMassProperties(RigidBody expected, RigidBody actual, String what) {
		assertEquals(expected.getMass(), actual.getMass(), EPS, what + ": mass");
		assertEquals(expected.getCM().getX(), actual.getCM().getX(), EPS, what + ": CG");
		assertEquals(expected.getRotationalInertia(), actual.getRotationalInertia(), EPS, what + ": roll inertia");
		assertEquals(expected.getLongitudinalInertia(), actual.getLongitudinalInertia(), EPS,
				what + ": pitch inertia");
	}

	/**
	 * Overriding a subassembly's mass with the mass it already has must change nothing. For a component with
	 * its own mass (here a body tube carrying a payload), the override used to place the whole subassembly
	 * mass at the tube's own CG, discarding the payload's position.
	 */
	@Test
	public void testSubassemblyMassOverrideWithTrueMassChangesNothing() {
		build();
		RigidBody before = structure();
		double subtreeMass = tube.getComponentMass() + payload.getComponentMass();

		tube.setMassOverridden(true);
		tube.setSubcomponentsOverriddenMass(true);
		tube.setOverrideMass(subtreeMass);

		assertSameMassProperties(before, structure(), "same-mass override");
	}

	/**
	 * A subassembly mass override keeps the subassembly's geometric mass distribution, scaled to the
	 * measured mass (as already done for inertia): its CG stays put and its mass and inertia scale.
	 * The result must equal scaling every part of the subassembly by the same factor.
	 */
	@Test
	public void testSubassemblyMassOverrideScalesDistribution() {
		final double k = 1.7;

		build();
		double tubeMass = tube.getComponentMass();
		double payloadMass = payload.getComponentMass();
		// Reference: each part individually overridden to k times its mass (same distribution, k times heavier)
		tube.setMassOverridden(true);
		tube.setOverrideMass(k * tubeMass);
		payload.setMassOverridden(true);
		payload.setOverrideMass(k * payloadMass);
		RigidBody reference = structure();

		build();
		tube.setMassOverridden(true);
		tube.setSubcomponentsOverriddenMass(true);
		tube.setOverrideMass(k * (tubeMass + payloadMass));

		assertSameMassProperties(reference, structure(), "scaled subassembly");
	}

	/** The reference method itself: combining the separately built parts reproduces the whole rocket. */
	@Test
	public void testCombinedPartsReproduceWholeRocket() {
		RigidBody nosePart = noseOnly();
		build(false, true);
		RigidBody tubePart = structure();
		build();
		assertSameMassProperties(structure(), combine(nosePart, tubePart, NOSE_LENGTH), "combined parts");
	}

}
