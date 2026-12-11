package info.openrocket.core.aerodynamics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.Module;

import info.openrocket.core.ServicesForTesting;
import info.openrocket.core.aerodynamics.barrowman.FinSetCalc;
import info.openrocket.core.logging.WarningSet;
import info.openrocket.core.plugin.PluginModule;
import info.openrocket.core.rocketcomponent.Rocket;
import info.openrocket.core.rocketcomponent.TrapezoidFinSet;
import info.openrocket.core.startup.Application;
import info.openrocket.core.util.TestRockets;
import info.openrocket.core.util.Transformation;

/**
 * Subsonic roll damping of one fin (technical documentation, roll dynamics): each spanwise strip at distance
 * r + y from the axis meets the air at the angle omega (r + y) / V, capped at 15 degrees where the code assumes
 * the strip has stalled, so the damping moment coefficient is
 * 2 pi / beta * integral of c (r + y) min(omega (r + y) / V, 15 deg) dy / (A_ref L_ref).
 * Below the cap this is 2 pi omega / (beta V) * integral of c (r + y)^2 dy. For a rectangular fin (constant chord c,
 * span s) the integrals are closed-form.
 */
public class FinRollDampingTest {
	private static final double STALL = Math.toRadians(15);

	@BeforeAll
	public static void setup() {
		Module applicationModule = new ServicesForTesting();
		Module pluginModule = new PluginModule();
		Injector injector = Guice.createInjector(applicationModule, pluginModule);
		Application.setInjector(injector);
	}

	private static Rocket rectangularFinRocket() {
		Rocket rocket = TestRockets.makeEstesAlphaIII();
		TrapezoidFinSet fins = (TrapezoidFinSet) rocket.getChild(0).getChild(1).getChild(0);
		fins.setRootChord(0.05);
		fins.setTipChord(0.05);
		fins.setSweep(0);
		fins.setHeight(0.04);
		return rocket;
	}

	private static TrapezoidFinSet fins(Rocket rocket) {
		return (TrapezoidFinSet) rocket.getChild(0).getChild(1).getChild(0);
	}

	/** Roll rate at which the fin tip meets the air at the given angle. */
	private static double rollRate(Rocket rocket, FlightConditions conditions, double tipAngle) {
		TrapezoidFinSet fins = fins(rocket);
		return tipAngle * conditions.getVelocity() / (fins.getBodyRadius() + fins.getSpan());
	}

	private static double damping(Rocket rocket, FlightConditions conditions) {
		AerodynamicForces forces = new AerodynamicForces();
		new FinSetCalc(fins(rocket)).calculateNonaxialForces(conditions, Transformation.IDENTITY, forces,
				new WarningSet());
		return forces.getCrollDamp();
	}

	/** Closed form for one rectangular fin. */
	private static double analytic(Rocket rocket, FlightConditions conditions) {
		TrapezoidFinSet fins = fins(rocket);
		final double c = fins.getRootChord();
		final double r = fins.getBodyRadius();
		final double tip = r + fins.getSpan();
		final double k = Math.abs(conditions.getRollRate()) / conditions.getVelocity();
		// distance from the axis beyond which the strips are stalled
		final double stallStart = Math.min(Math.max(STALL / k, r), tip);
		final double integral = c * k * (Math.pow(stallStart, 3) - Math.pow(r, 3)) / 3
				+ c * STALL * (tip * tip - stallStart * stallStart) / 2;
		return Math.signum(conditions.getRollRate()) * 2 * Math.PI / conditions.getBeta() * integral
				/ (conditions.getRefArea() * conditions.getRefLength());
	}

	private static FlightConditions conditions(Rocket rocket, double mach, double tipAngle) {
		FlightConditions conditions = new FlightConditions(rocket.getSelectedConfiguration());
		conditions.setMach(mach);
		conditions.setAOA(0);
		conditions.setRollRate(rollRate(rocket, conditions, tipAngle));
		return conditions;
	}

	@ParameterizedTest
	@CsvSource({ "0.3, 5", "0.3, 14.99", "0.3, 15.01", "0.3, 30", "0.3, 60", "0.5, 10", "0.5, 20" })
	public void testMatchesStripIntegral(double mach, double tipAngleDegrees) {
		Rocket rocket = rectangularFinRocket();
		FlightConditions conditions = conditions(rocket, mach, Math.toRadians(tipAngleDegrees));
		final double expected = analytic(rocket, conditions);
		assertEquals(expected, damping(rocket, conditions), 0.01 * expected);
	}

	/**
	 * Supersonic: Busemann's second-order theory, the local lift coefficient of a strip at angle theta being
	 * K1 theta + K2 theta^2 + K3 theta^3 with K1 = 2 / beta, K2 = ((gamma + 1) M^4 - 4 beta^2) / (4 beta^4),
	 * K3 = ((gamma + 1) M^8 + (2 gamma^2 - 7 gamma - 5) M^6 + 10 (gamma + 1) M^4 + 8) / (6 beta^7). With
	 * theta = omega (r + y) / V the moment integral of c (r + y) times it is closed-form for a rectangular fin.
	 */
	@ParameterizedTest
	// tip angles below 15 degrees: above it the code applies its subsonic stall cap at any Mach number
	@CsvSource({ "2.0, 5", "2.0, 12", "3.0, 10" })
	public void testSupersonicMatchesStripIntegral(double mach, double tipAngleDegrees) {
		Rocket rocket = rectangularFinRocket();
		FlightConditions conditions = conditions(rocket, mach, Math.toRadians(tipAngleDegrees));
		TrapezoidFinSet fins = fins(rocket);
		final double gamma = 1.4;
		final double beta = Math.sqrt(mach * mach - 1);
		final double[] k = { 2 / beta,
				((gamma + 1) * Math.pow(mach, 4) - 4 * beta * beta) / (4 * Math.pow(beta, 4)),
				((gamma + 1) * Math.pow(mach, 8) + (2 * gamma * gamma - 7 * gamma - 5) * Math.pow(mach, 6)
						+ 10 * (gamma + 1) * Math.pow(mach, 4) + 8) / (6 * Math.pow(beta, 7)) };
		final double c = fins.getRootChord();
		final double r = fins.getBodyRadius();
		final double tip = r + fins.getSpan();
		final double w = conditions.getRollRate() / conditions.getVelocity();
		double integral = 0;
		for (int n = 1; n <= 3; n++) {
			integral += k[n - 1] * Math.pow(w, n) * c * (Math.pow(tip, n + 2) - Math.pow(r, n + 2)) / (n + 2);
		}
		final double expected = integral / (conditions.getRefArea() * conditions.getRefLength());
		assertEquals(expected, damping(rocket, conditions), 0.01 * expected);
	}

	/** Crossing the stall cap at the tip changes nothing abruptly. */
	@Test
	public void testContinuousAtStallCap() {
		Rocket rocket = rectangularFinRocket();
		final double below = damping(rocket, conditions(rocket, 0.3, Math.toRadians(14.999)));
		final double above = damping(rocket, conditions(rocket, 0.3, Math.toRadians(15.001)));
		// the roll rate itself differs by 0.013%
		assertEquals(below, above, 0.001 * below);
	}
}
