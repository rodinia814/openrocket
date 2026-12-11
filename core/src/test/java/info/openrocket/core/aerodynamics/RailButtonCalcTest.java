package info.openrocket.core.aerodynamics;

import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.ParameterizedTest;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import info.openrocket.core.logging.WarningSet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.Module;

import info.openrocket.core.ServicesForTesting;
import info.openrocket.core.aerodynamics.barrowman.RailButtonCalc;
import info.openrocket.core.plugin.PluginModule;
import info.openrocket.core.rocketcomponent.FlightConfiguration;
import info.openrocket.core.rocketcomponent.BodyTube;
import info.openrocket.core.rocketcomponent.RailButton;
import info.openrocket.core.rocketcomponent.Rocket;
import info.openrocket.core.rocketcomponent.position.AxialMethod;
import info.openrocket.core.startup.Application;
import info.openrocket.core.util.TestRockets;

public class RailButtonCalcTest {
	protected final double EPSILON = 0.0001;

	private static Injector injector;

	@BeforeAll
	public static void setup() {
		Module applicationModule = new ServicesForTesting();
		Module pluginModule = new PluginModule();

		injector = Guice.createInjector(applicationModule, pluginModule);
		Application.setInjector(injector);
	}

	private static RailButton button1010(Rocket rocket, double axialPosition) {
		BodyTube tube = (BodyTube) rocket.getChild(0).getChild(1);
		// Replace the launch lug with a (single) railbutton
		tube.removeChild(tube.getChild(1));
		RailButton button = new RailButton();
		tube.addChild(button);
		// Button parameters from Binder Design standard 1010
		button.setOuterDiameter(0.011);
		button.setInnerDiameter(0.006);
		button.setBaseHeight(0.002);
		button.setFlangeHeight(0.002);
		button.setTotalHeight(0.008);
		button.setAxialMethod(AxialMethod.ABSOLUTE);
		button.setAxialOffset(axialPosition);
		return button;
	}

	private static double pressureCD(RailButton button, FlightConditions conditions) {
		return new RailButtonCalc(button).calculatePressureCD(conditions,
				BarrowmanCalculator.calculateStagnationCD(conditions.getMach()), 0, new WarningSet());
	}

	/**
	 * A cylinder's drag coefficient from Gowen and Perkins (NACA TN-2960, Figure 7) is its drag divided by the
	 * free-stream dynamic pressure and its frontal area. With no boundary layer in front of the button (at the nose
	 * tip) its CD, referenced to the rocket's area, is therefore Cd(M) * A_button / A_ref, with no further factor.
	 */
	@ParameterizedTest
	@CsvSource({ "0.2, 1.22", "0.5, 1.4", "0.8, 1.7667" }) // 0.8: between 1.6 at Mach 0.7 and 2.1 at Mach 1.0
	public void testFreeStreamButtonFollowsTN2960(double mach, double cylinderCD) {
		Rocket rocket = TestRockets.makeEstesAlphaIII();
		RailButton button = button1010(rocket, 0.0);
		FlightConditions conditions = new FlightConditions(rocket.getSelectedConfiguration());
		conditions.setMach(mach);
		// frontal area: the button's height times its outer diameter, less the notch
		final double frontalArea = 0.008 * 0.011 - (0.011 - 0.006) * button.getInnerHeight();
		assertEquals(cylinderCD * frontalArea / conditions.getRefArea(), pressureCD(button, conditions),
				1e-4 * cylinderCD * frontalArea / conditions.getRefArea());
	}

	/** Partly inside the boundary layer the button meets slower air, so its drag is lower, but not zero. */
	@ParameterizedTest
	@ValueSource(doubles = { 0.2, 0.5, 0.8 })
	public void testBoundaryLayerReducesButtonDrag(double mach) {
		Rocket rocket = TestRockets.makeEstesAlphaIII();
		FlightConditions conditions = new FlightConditions(rocket.getSelectedConfiguration());
		conditions.setMach(mach);
		final double freeStream = pressureCD(button1010(rocket, 0.0), conditions);
		rocket = TestRockets.makeEstesAlphaIII();
		final double aft = pressureCD(button1010(rocket, 0.2), conditions);
		assertTrue(aft > 0 && aft < freeStream, "free stream " + freeStream + ", 0.2 m aft " + aft);
	}

	@Test
	public void testRailButtonAtOrForwardOfNoseTipIsFinite() {
		Rocket rocket = TestRockets.makeEstesAlphaIII();
		FlightConfiguration config = rocket.getSelectedConfiguration();
		BodyTube tube = (BodyTube) rocket.getChild(0).getChild(1);

		RailButton button = new RailButton();
		tube.addChild(button);
		button.setOuterDiameter(0.011);
		button.setInnerDiameter(0.006);
		button.setBaseHeight(0.002);
		button.setFlangeHeight(0.002);
		button.setTotalHeight(0.008);
		button.setAxialMethod(AxialMethod.ABSOLUTE);

		FlightConditions conditions = new FlightConditions(config);
		conditions.setMach(0.5);
		BarrowmanCalculator barrowmanObj = new BarrowmanCalculator();
		double stagCD = barrowmanObj.calculateStagnationCD(conditions.getMach());

		for (double x : new double[] { 0.0, -0.05 }) {
			button.setAxialOffset(x);
			RailButtonCalc calc = new RailButtonCalc(button);
			double cd = calc.calculatePressureCD(conditions, stagCD, 0, new WarningSet());
			assertTrue(Double.isFinite(cd) && cd > 0.0,
					"Rail button CD should be finite and positive at x=" + x);
		}
	}

	@Test
	public void testRailButtonZeroMachZeroHeightAndZeroDensityAreFinite() {
		Rocket rocket = TestRockets.makeEstesAlphaIII();
		FlightConfiguration config = rocket.getSelectedConfiguration();
		BodyTube tube = (BodyTube) rocket.getChild(0).getChild(1);

		RailButton button = new RailButton();
		tube.addChild(button);
		button.setOuterDiameter(0.011);
		button.setInnerDiameter(0.006);
		button.setBaseHeight(0.002);
		button.setFlangeHeight(0.002);
		button.setTotalHeight(0.008);
		button.setAxialMethod(AxialMethod.ABSOLUTE);
		button.setAxialOffset(0.2);

		BarrowmanCalculator barrowmanObj = new BarrowmanCalculator();
		RailButtonCalc calc = new RailButtonCalc(button);

		// Zero Mach
		FlightConditions zeroMach = new FlightConditions(config);
		zeroMach.setMach(0.0);
		double zeroMachCD = calc.calculatePressureCD(zeroMach,
				barrowmanObj.calculateStagnationCD(0.0), 0, new WarningSet());
		assertTrue(Double.isFinite(zeroMachCD) && zeroMachCD >= 0.0,
				"Rail button CD at Mach 0 should be finite");

		// Zero density atmosphere (density underflows to 0 at extreme low pressure)
		FlightConditions zeroDensity = new FlightConditions(config);
		zeroDensity.getAtmosphericConditions().setPressure(Double.MIN_VALUE);
		assertEquals(0.0, zeroDensity.getAtmosphericConditions().getDensity(),
				"Extreme low pressure should underflow density to zero");
		zeroDensity.setMach(0.5);
		double zeroDensityCD = calc.calculatePressureCD(zeroDensity,
				barrowmanObj.calculateStagnationCD(0.5), 0, new WarningSet());
		assertTrue(Double.isFinite(zeroDensityCD) && zeroDensityCD >= 0.0,
				"Rail button CD at zero density should be finite");

		// Zero height button
		button.setBaseHeight(0.0);
		button.setFlangeHeight(0.0);
		button.setTotalHeight(0.0);
		FlightConditions subsonic = new FlightConditions(config);
		subsonic.setMach(0.5);
		double zeroHeightCD = new RailButtonCalc(button).calculatePressureCD(subsonic,
				barrowmanObj.calculateStagnationCD(0.5), 0, new WarningSet());
		assertEquals(0.0, zeroHeightCD, EPSILON, "Zero-height rail button should have zero CD");
	}
}
