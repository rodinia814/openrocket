package info.openrocket.core.rocketcomponent;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import info.openrocket.core.rocketcomponent.position.AxialMethod;
import info.openrocket.core.util.BaseTestCase;

/**
 * Unit moments of inertia of a tube fin set, compared with the closed form for N thin-walled tubes of outer
 * radius Ro, inner radius Ri and length L, each centred at distance d = Rb + Ro from the rocket axis (Rb =
 * body radius), equally spaced around it. Per unit total mass:
 * <ul>
 * <li>roll: (Ro^2 + Ri^2)/2 + d^2 (parallel-axis theorem; every tube is at distance d from the axis)</li>
 * <li>pitch/yaw, N >= 2: (3(Ro^2 + Ri^2) + L^2)/12 + d^2/2, the mean of Iyy and Izz (FinSet convention;
 * exact for N >= 3, where the sum of sin^2 over equally spaced azimuths is N/2)</li>
 * </ul>
 */
public class TubeFinSetInertiaTest extends BaseTestCase {
	private static final double RB = 0.025;
	private static final double RO = 0.012;
	private static final double RI = 0.011;
	private static final double L = 0.08;

	private static TubeFinSet build(int fins, double axialOffset) {
		Rocket rocket = new Rocket();
		AxialStage stage = new AxialStage();
		rocket.addChild(stage);
		BodyTube body = new BodyTube(0.5, RB, 0.001);
		stage.addChild(body);
		TubeFinSet set = new TubeFinSet();
		set.setFinCount(fins);
		set.setOuterRadiusAutomatic(false);
		set.setOuterRadius(RO);
		set.setThickness(RO - RI);
		set.setLength(L);
		body.addChild(set);
		set.setAxialMethod(AxialMethod.BOTTOM);
		set.setAxialOffset(axialOffset);
		return set;
	}

	@ParameterizedTest
	@ValueSource(ints = { 2, 3, 4, 6 })
	public void testUnitInertiasMatchClosedForm(int fins) {
		TubeFinSet set = build(fins, 0);
		assertEquals(RB, set.getBodyRadius(), 1e-12);
		final double d = RB + RO;
		assertEquals((RO * RO + RI * RI) / 2 + d * d, set.getRotationalUnitInertia(), 1e-12, "roll");
		assertEquals((3 * (RO * RO + RI * RI) + L * L) / 12 + d * d / 2, set.getLongitudinalUnitInertia(), 1e-12,
				"pitch");
	}

	/** Inertia about the set's own CG cannot depend on where the set sits along the tube. */
	@ParameterizedTest
	@ValueSource(ints = { 1, 3, 4 })
	public void testUnitInertiasIndependentOfAxialPosition(int fins) {
		TubeFinSet aft = build(fins, 0);
		TubeFinSet forward = build(fins, -0.2);
		assertEquals(aft.getRotationalUnitInertia(), forward.getRotationalUnitInertia(), 1e-15);
		assertEquals(aft.getLongitudinalUnitInertia(), forward.getLongitudinalUnitInertia(), 1e-15);
	}

	/** A single tube: inertias about its own axis, unchanged by this fix. */
	@ParameterizedTest
	@ValueSource(ints = { 1 })
	public void testSingleTubeAboutItsOwnCG(int fins) {
		TubeFinSet set = build(fins, 0);
		assertEquals((RO * RO + RI * RI) / 2, set.getRotationalUnitInertia(), 1e-12);
		assertEquals((3 * (RO * RO + RI * RI) + L * L) / 12, set.getLongitudinalUnitInertia(), 1e-12);
	}
}
