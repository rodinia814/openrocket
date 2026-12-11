package info.openrocket.core.masscalc;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import info.openrocket.core.rocketcomponent.AxialStage;
import info.openrocket.core.rocketcomponent.BodyTube;
import info.openrocket.core.rocketcomponent.CenteringRing;
import info.openrocket.core.rocketcomponent.ClusterConfiguration;
import info.openrocket.core.rocketcomponent.FlightConfiguration;
import info.openrocket.core.rocketcomponent.InnerTube;
import info.openrocket.core.rocketcomponent.LaunchLug;
import info.openrocket.core.rocketcomponent.RailButton;
import info.openrocket.core.rocketcomponent.Rocket;
import info.openrocket.core.rocketcomponent.position.AxialMethod;
import info.openrocket.core.util.BaseTestCase;

/**
 * Components with several instances (inner tube clusters, launch lug and rail button pairs, lines of centering
 * rings) are one mass with the instances' spread: by the parallel-axis theorem, each instance at distance d from
 * the set's CG adds m*d^2 to the inertia about that CG. The references are independent: the same instances built
 * as separate single components, combined by the mass calculation, or the closed form.
 */
public class InstanceSpreadInertiaTest extends BaseTestCase {
	private static final double EPS = 1e-12;

	private Rocket rocket;
	private BodyTube body;

	private void newRocket() {
		rocket = new Rocket();
		AxialStage stage = new AxialStage();
		rocket.addChild(stage);
		body = new BodyTube(0.5, 0.04, 0.001);
		stage.addChild(body);
		rocket.enableEvents();
	}

	private RigidBody structure() {
		FlightConfiguration config = rocket.getSelectedConfiguration();
		config.setAllStages();
		return MassCalculator.calculateStructure(config);
	}

	private InnerTube innerTube() {
		InnerTube tube = new InnerTube();
		tube.setAxialMethod(AxialMethod.BOTTOM);
		tube.setAxialOffset(0);
		tube.setLength(0.12);
		tube.setOuterRadius(0.0095);
		tube.setThickness(0.0005);
		return tube;
	}

	private static void assertSameMassProperties(RigidBody expected, RigidBody actual) {
		assertEquals(expected.getMass(), actual.getMass(), EPS, "mass");
		assertEquals(expected.getCM().getX(), actual.getCM().getX(), EPS, "CG x");
		assertEquals(expected.getCM().getY(), actual.getCM().getY(), EPS, "CG y");
		assertEquals(expected.getCM().getZ(), actual.getCM().getZ(), EPS, "CG z");
		assertEquals(expected.getIxx(), actual.getIxx(), EPS, "Ixx");
		assertEquals(expected.getIyy(), actual.getIyy(), EPS, "Iyy");
	}

	/** A single inner tube with a radial offset has its CG at the offset. */
	@ParameterizedTest
	@ValueSource(doubles = { 0, Math.PI / 2, 2.0 })
	public void testSingleOffsetInnerTubeCGAtOffset(double direction) {
		newRocket();
		InnerTube tube = innerTube();
		tube.setRadialPosition(0.02);
		tube.setRadialDirection(direction);
		body.addChild(tube);
		assertEquals(0.02 * Math.cos(direction), tube.getComponentCG().getY(), EPS);
		assertEquals(0.02 * Math.sin(direction), tube.getComponentCG().getZ(), EPS);
	}

	/**
	 * A 4-ring cluster of inner tubes has the same mass properties as four single tubes placed at the cluster's
	 * positions.
	 */
	@Test
	public void testFourRingClusterEqualsFourSingleTubes() {
		newRocket();
		InnerTube cluster = innerTube();
		cluster.setClusterConfiguration(ClusterConfiguration.CONFIGURATIONS[5]);
		cluster.setClusterScale(1.2);
		body.addChild(cluster);
		RigidBody actual = structure();
		final double half = cluster.getClusterSeparation() / 2;

		newRocket();
		for (int i = 0; i < 4; i++) {
			InnerTube tube = innerTube();
			tube.setRadialPosition(half * Math.sqrt(2));
			tube.setRadialDirection(Math.PI / 4 + i * Math.PI / 2);
			body.addChild(tube);
		}
		assertSameMassProperties(structure(), actual);
	}

	/** Closed form for the cluster's unit inertias: each tube is at s/sqrt(2) from the cluster axis. */
	@Test
	public void testFourRingClusterUnitInertias() {
		newRocket();
		InnerTube single = innerTube();
		body.addChild(single);
		InnerTube cluster = innerTube();
		cluster.setClusterConfiguration(ClusterConfiguration.CONFIGURATIONS[5]);
		cluster.setClusterScale(1.2);
		body.addChild(cluster);
		final double s = cluster.getClusterSeparation();
		assertEquals(single.getRotationalUnitInertia() + s * s / 2, cluster.getRotationalUnitInertia(), EPS);
		assertEquals(single.getLongitudinalUnitInertia() + s * s / 4, cluster.getLongitudinalUnitInertia(), EPS);
	}

	/** A pair of launch lugs a distance L apart: each is L/2 from the pair's CG, along the axis. */
	@Test
	public void testLaunchLugPairUnitInertias() {
		newRocket();
		LaunchLug single = new LaunchLug();
		body.addChild(single);
		LaunchLug pair = new LaunchLug();
		pair.setInstanceCount(2);
		pair.setInstanceSeparation(0.2);
		body.addChild(pair);
		assertEquals(single.getRotationalUnitInertia(), pair.getRotationalUnitInertia(), EPS);
		assertEquals(single.getLongitudinalUnitInertia() + 0.1 * 0.1, pair.getLongitudinalUnitInertia(), EPS);
	}

	/** Three centering rings 0.1 m apart: mean squared distance from the middle one is 2/3 * 0.1^2. */
	@Test
	public void testCenteringRingLineUnitInertias() {
		newRocket();
		CenteringRing single = new CenteringRing();
		body.addChild(single);
		CenteringRing line = new CenteringRing();
		line.setInstanceCount(3);
		line.setInstanceSeparation(0.1);
		body.addChild(line);
		assertEquals(single.getRotationalUnitInertia(), line.getRotationalUnitInertia(), EPS);
		assertEquals(single.getLongitudinalUnitInertia() + 2.0 / 3 * 0.01, line.getLongitudinalUnitInertia(), EPS);
	}

	/** Rail buttons are point masses, but a pair 0.3 m apart has the spread of two points 0.15 m from its CG. */
	@Test
	public void testRailButtonPairUnitInertias() {
		newRocket();
		RailButton pair = new RailButton();
		pair.setInstanceCount(2);
		pair.setInstanceSeparation(0.3);
		body.addChild(pair);
		assertEquals(0, pair.getRotationalUnitInertia(), EPS);
		assertEquals(0.15 * 0.15, pair.getLongitudinalUnitInertia(), EPS);
	}
}
