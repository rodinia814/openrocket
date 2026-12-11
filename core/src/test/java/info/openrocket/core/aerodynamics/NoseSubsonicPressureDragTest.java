package info.openrocket.core.aerodynamics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.Module;

import info.openrocket.core.ServicesForTesting;
import info.openrocket.core.aerodynamics.barrowman.SymmetricComponentCalc;
import info.openrocket.core.logging.WarningSet;
import info.openrocket.core.plugin.PluginModule;
import info.openrocket.core.rocketcomponent.NoseCone;
import info.openrocket.core.rocketcomponent.Rocket;
import info.openrocket.core.rocketcomponent.Transition;
import info.openrocket.core.startup.Application;
import info.openrocket.core.util.TestRockets;

/**
 * The low subsonic pressure drag of a nose cone is 0.8 sin^2(phi), phi being the angle at which the nose meets the
 * body (technical documentation, "Summary of nose cone drag calculation"). Power series noses with n &ge; 0.5 and
 * parabolic noses with K' &lt; 1 meet the body at an angle; the reference angle here is from the analytic slope of
 * the shape at its base:
 * power series r = R (x/L)^n: dr/dx = n R / L; parabolic r = R (2x/L - K'(x/L)^2) / (2 - K'): dr/dx = 2 R (1 - K')
 * / ((2 - K') L).
 */
public class NoseSubsonicPressureDragTest {

	@BeforeAll
	public static void setup() {
		Module applicationModule = new ServicesForTesting();
		Module pluginModule = new PluginModule();
		Injector injector = Guice.createInjector(applicationModule, pluginModule);
		Application.setInjector(injector);
	}

	private static NoseCone nose(Rocket rocket, Transition.Shape shape, double param, double fineness) {
		NoseCone nose = (NoseCone) rocket.getChild(0).getChild(0);
		nose.setShapeType(shape);
		nose.setShapeParameter(param);
		nose.setLength(2 * fineness * nose.getAftRadius());
		return nose;
	}

	/** Pressure CD of the nose, referenced to its own base area. */
	private static double pressureCD(Transition.Shape shape, double param, double fineness, double mach) {
		Rocket rocket = TestRockets.makeEstesAlphaIII();
		NoseCone nose = nose(rocket, shape, param, fineness);
		FlightConditions conditions = new FlightConditions(rocket.getSelectedConfiguration());
		conditions.setAOA(0);
		conditions.setMach(mach);
		double frontalArea = Math.PI * nose.getAftRadius() * nose.getAftRadius();
		return new SymmetricComponentCalc(nose).calculatePressureCD(conditions, 0, 0, new WarningSet())
				* conditions.getRefArea() / frontalArea;
	}

	private static double analyticCD0(Transition.Shape shape, double param, double fineness) {
		// slope dr/dx at the base, with R = 1 and L = 2 * fineness
		final double length = 2 * fineness;
		final double slope = (shape == Transition.Shape.POWER) ? param / length
				: 2 * (1 - param) / ((2 - param) * length);
		final double sinPhi = slope / Math.hypot(1, slope);
		return 0.8 * sinPhi * sinPhi;
	}

	@ParameterizedTest
	@CsvSource({ "POWER, 0.5, 0.5", "POWER, 0.5, 1", "POWER, 0.5, 3", "POWER, 0.75, 0.5", "POWER, 0.75, 1",
			"POWER, 0.75, 3", "PARABOLIC, 0.5, 0.5", "PARABOLIC, 0.5, 1", "PARABOLIC, 0.5, 3",
			"PARABOLIC, 0.75, 1" })
	public void testLowSubsonicPressureDrag(Transition.Shape shape, double param, double fineness) {
		final double expected = analyticCD0(shape, param, fineness);
		// 4%: the code takes the joint angle from the secant over the last 1% of the length, not the tangent; for
		// parabolic K' = 0.75 the secant slope is 1.5% steeper (0.5075 vs 0.5 R/L), 3% in sin^2
		assertEquals(expected, pressureCD(shape, param, fineness, 0.3), 0.04 * expected,
				shape + " " + param + " fineness " + fineness);
	}

	/** Just below n = 0.5 the shape takes the other branch of the data; the drag must not jump. */
	@ParameterizedTest
	@CsvSource({ "1", "3" })
	public void testContinuousAcrossPowerHalf(double fineness) {
		final double below = pressureCD(Transition.Shape.POWER, 0.49, fineness, 0.3);
		final double at = pressureCD(Transition.Shape.POWER, 0.5, fineness, 0.3);
		// the low subsonic drag 0.8 sin^2(phi) itself changes by about 4% between n = 0.49 and 0.5
		assertEquals(below, at, 0.05 * below);
	}

	/**
	 * The pressure drag does not decrease with Mach number up to Mach 1 (beyond it the measured data have a
	 * transonic peak).
	 */
	@Test
	public void testNonDecreasingWithMach() {
		for (Transition.Shape shape : new Transition.Shape[] { Transition.Shape.POWER, Transition.Shape.PARABOLIC }) {
			for (double param : new double[] { 0.5, 0.6, 0.75, 0.9 }) {
				for (double fineness : new double[] { 0.5, 1, 3 }) {
					double previous = 0;
					for (double m = 0; m <= 1.0001; m += 0.025) {
						double cd = pressureCD(shape, param, fineness, m);
						assertTrue(cd >= previous - 1e-9,
								shape + " " + param + " fineness " + fineness + " decreases at Mach " + m);
						previous = cd;
					}
				}
			}
		}
	}
}
