package info.openrocket.core.aerodynamics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.Module;

import info.openrocket.core.ServicesForTesting;
import info.openrocket.core.logging.WarningSet;
import info.openrocket.core.plugin.PluginModule;
import info.openrocket.core.rocketcomponent.BodyTube;
import info.openrocket.core.rocketcomponent.FlightConfiguration;
import info.openrocket.core.rocketcomponent.RocketComponent;
import info.openrocket.core.rocketcomponent.Rocket;
import info.openrocket.core.util.TestRockets;
import info.openrocket.core.startup.Application;

/**
 * A CD override replaces the drag of the component it is set on, and nothing else. The body friction correction
 * 1 + 1/(2f) depends on the fineness ratio f of the rocket's body, a property of its shape, so overriding one
 * component must leave the friction drag of every other component unchanged.
 */
public class OverrideFrictionIsolationTest {

	@BeforeAll
	public static void setup() {
		Module applicationModule = new ServicesForTesting();
		Module pluginModule = new PluginModule();
		Injector injector = Guice.createInjector(applicationModule, pluginModule);
		Application.setInjector(injector);
	}

	private static double bodyTubeFriction(Rocket rocket, double mach) {
		FlightConfiguration config = rocket.getSelectedConfiguration();
		FlightConditions conditions = new FlightConditions(config);
		conditions.setMach(mach);
		conditions.setAOA(0);
		Map<RocketComponent, AerodynamicForces> forces = new BarrowmanCalculator().getForceAnalysis(config,
				conditions, new WarningSet());
		return forces.get(bodyTube(rocket)).getFrictionCD();
	}

	private static BodyTube bodyTube(Rocket rocket) {
		return (BodyTube) rocket.getChild(0).getChild(1);
	}

	@ParameterizedTest
	@ValueSource(doubles = { 0.3, 0.8, 2.0 })
	public void testNoseOverrideLeavesBodyFrictionUnchanged(double mach) {
		Rocket rocket = TestRockets.makeEstesAlphaIII();
		final double reference = bodyTubeFriction(rocket, mach);
		RocketComponent nose = rocket.getChild(0).getChild(0);
		nose.setCDOverridden(true);
		nose.setOverrideCD(0.2);
		assertEquals(reference, bodyTubeFriction(rocket, mach), 1e-9 * reference);
	}

	/** An override on a fin set, not part of the body, already left the body friction unchanged. */
	@ParameterizedTest
	@ValueSource(doubles = { 0.3 })
	public void testFinOverrideLeavesBodyFrictionUnchanged(double mach) {
		Rocket rocket = TestRockets.makeEstesAlphaIII();
		final double reference = bodyTubeFriction(rocket, mach);
		RocketComponent fins = bodyTube(rocket).getChild(0);
		fins.setCDOverridden(true);
		fins.setOverrideCD(0.2);
		assertEquals(reference, bodyTubeFriction(rocket, mach), 1e-9 * reference);
	}
}
