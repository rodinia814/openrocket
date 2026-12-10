package info.openrocket.core.rocketcomponent;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import info.openrocket.core.util.BaseTestCase;
import info.openrocket.core.util.CoordinateIF;

/**
 * Automatic holes of centering rings around clustered and offset inner tubes (#3051, #870).
 */
public class CenteringRingTest extends BaseTestCase {

	private static final double BODY_INNER_RADIUS = 0.035;
	private static final double TUBE_RADIUS = 0.0095;
	private static final double RING_LENGTH = 0.003;
	private static final double EPS = 1e-9;

	private static ClusterConfiguration configuration(String name) {
		for (ClusterConfiguration c : ClusterConfiguration.CONFIGURATIONS) {
			if (c.getXMLName().equals(name)) {
				return c;
			}
		}
		throw new IllegalArgumentException(name);
	}

	/** A body tube holding an inner tube and an automatic centering ring at its front end. */
	private static CenteringRing ringAround(InnerTube tube) {
		BodyTube body = new BodyTube(0.5, BODY_INNER_RADIUS + 0.001, 0.001);
		tube.setLength(0.1);
		tube.setOuterRadius(TUBE_RADIUS);
		tube.setThickness(0.0005);
		body.addChild(tube);

		CenteringRing ring = new CenteringRing();
		ring.setLength(RING_LENGTH);
		body.addChild(ring);
		return ring;
	}

	private static double density(CenteringRing ring) {
		return ring.getMaterial().getDensity();
	}

	@Test
	public void testSingleCentredTubeUnchanged() {
		CenteringRing ring = ringAround(new InnerTube());

		assertEquals(TUBE_RADIUS, ring.getInnerRadius(), EPS);
		double expected = Math.PI * (BODY_INNER_RADIUS * BODY_INNER_RADIUS - TUBE_RADIUS * TUBE_RADIUS)
				* RING_LENGTH * density(ring);
		assertEquals(expected, ring.getComponentMass(), EPS);
		CoordinateIF cg = ring.getComponentCG();
		assertEquals(RING_LENGTH / 2, cg.getX(), EPS);
		assertEquals(0, cg.getY(), EPS);
		assertEquals(0, cg.getZ(), EPS);
	}

	@Test
	public void testClusterHasOneHolePerTube() {
		InnerTube tube = new InnerTube();
		tube.setClusterConfiguration(configuration("3-ring"));
		CenteringRing ring = ringAround(tube);

		List<CenteringRing.Hole> holes = ring.getInnerHoles();
		List<CoordinateIF> points = tube.getClusterPoints();
		assertEquals(3, holes.size());
		for (int i = 0; i < 3; i++) {
			assertEquals(points.get(i).getY(), holes.get(i).y(), EPS);
			assertEquals(points.get(i).getZ(), holes.get(i).z(), EPS);
			assertEquals(TUBE_RADIUS, holes.get(i).radius(), EPS);
		}

		double expectedMass = Math.PI * (BODY_INNER_RADIUS * BODY_INNER_RADIUS - 3 * TUBE_RADIUS * TUBE_RADIUS)
				* RING_LENGTH * density(ring);
		assertEquals(expectedMass, ring.getComponentMass(), EPS);

		// A symmetric cluster keeps the CG on the axis
		CoordinateIF cg = ring.getComponentCG();
		assertEquals(RING_LENGTH / 2, cg.getX(), EPS);
		assertEquals(0, cg.getY(), 1e-12);
		assertEquals(0, cg.getZ(), 1e-12);
		assertEquals(expectedMass, cg.getWeight(), EPS);
	}

	@Test
	public void testOffsetTubeMovesCGAwayFromHole() {
		InnerTube tube = new InnerTube();
		double offset = 0.015;
		tube.setRadialPosition(offset);
		tube.setRadialDirection(0);
		CenteringRing ring = ringAround(tube);

		List<CenteringRing.Hole> holes = ring.getInnerHoles();
		assertEquals(1, holes.size());
		assertEquals(offset, holes.get(0).y(), EPS);
		assertEquals(0, holes.get(0).z(), EPS);

		double outerArea = Math.PI * BODY_INNER_RADIUS * BODY_INNER_RADIUS;
		double holeArea = Math.PI * TUBE_RADIUS * TUBE_RADIUS;
		double netArea = outerArea - holeArea;
		assertEquals(netArea * RING_LENGTH * density(ring), ring.getComponentMass(), EPS);

		double cgY = -holeArea * offset / netArea;
		CoordinateIF cg = ring.getComponentCG();
		assertEquals(cgY, cg.getY(), EPS);
		assertEquals(0, cg.getZ(), EPS);

		// Rotational (about the CG) and longitudinal unit inertia of a disc with an offset hole
		double ro2 = BODY_INNER_RADIUS * BODY_INNER_RADIUS;
		double ri2 = TUBE_RADIUS * TUBE_RADIUS;
		double rotational = (outerArea * ro2 / 2 - holeArea * (ri2 / 2 + offset * offset)) / netArea - cgY * cgY;
		assertEquals(rotational, ring.getRotationalUnitInertia(), EPS);
		double longitudinal = (outerArea * ro2 / 4 - holeArea * (ri2 / 4 + offset * offset / 2)) / netArea
				- cgY * cgY / 2 + RING_LENGTH * RING_LENGTH / 12;
		assertEquals(longitudinal, ring.getLongitudinalUnitInertia(), EPS);
	}

	@Test
	public void testManualInnerRadiusIgnoresCluster() {
		InnerTube tube = new InnerTube();
		tube.setClusterConfiguration(configuration("3-ring"));
		CenteringRing ring = ringAround(tube);
		ring.setInnerRadius(0.02);

		assertEquals(0.02, ring.getInnerRadius(), EPS);
		double expected = Math.PI * (BODY_INNER_RADIUS * BODY_INNER_RADIUS - 0.02 * 0.02)
				* RING_LENGTH * density(ring);
		assertEquals(expected, ring.getComponentMass(), EPS);
	}
}
