package info.openrocket.core.simulation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.File;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import info.openrocket.core.document.OpenRocketDocument;
import info.openrocket.core.document.Simulation;
import info.openrocket.core.file.GeneralRocketLoader;
import info.openrocket.core.file.openrocket.ExampleFilesTest;
import info.openrocket.core.rocketcomponent.FinSet;
import info.openrocket.core.rocketcomponent.FlightConfiguration;
import info.openrocket.core.rocketcomponent.InstanceContext;
import info.openrocket.core.rocketcomponent.NoseCone;
import info.openrocket.core.rocketcomponent.Rocket;
import info.openrocket.core.rocketcomponent.RocketComponent;
import info.openrocket.core.simulation.listeners.AbstractSimulationListener;

/**
 * A simulation flies a clone of the flight configuration, which the rocket does not update when a component changes.
 * A listener may change a component during the flight (the RollControl example turns its fins), and the simulation
 * must see the change: where the component's instances are, and the structure's mass.
 */
public class ComponentChangeDuringSimulationTest {
	private static final String FILE = "src/main/resources/datafiles/examples/A simple model rocket.ork";

	@BeforeAll
	public static void setUp() throws Exception {
		ExampleFilesTest.setUp();
	}

	@AfterAll
	public static void tearDown() {
		ExampleFilesTest.tearDown();
	}

	private static <T extends RocketComponent> T find(Rocket rocket, Class<T> type) {
		for (RocketComponent c : rocket) {
			if (type.isInstance(c)) {
				return type.cast(c);
			}
		}
		throw new AssertionError("no " + type.getSimpleName());
	}

	@Test
	public void testClonedConfigurationPlacesAMovedComponent() throws Exception {
		OpenRocketDocument doc = new GeneralRocketLoader(new File(FILE)).load();
		Rocket rocket = doc.getRocket();
		FlightConfiguration clone = rocket.getSelectedConfiguration().clone();
		FinSet fins = find(rocket, FinSet.class);
		double before = clone.getActiveInstances().get(fins).get(0).getLocation().getX();

		fins.setAxialOffset(fins.getAxialOffset() - 0.01);

		List<InstanceContext> instances = clone.getActiveInstances().get(fins);
		assertNotNull(instances);
		assertEquals(before - 0.01, instances.get(0).getLocation().getX(), 1e-12);
	}

	/** Adds 100 g to the nose cone at the first step after one second, after the motor has burnt out. */
	private static class AddNoseMass extends AbstractSimulationListener {
		static double changeTime = Double.NaN;

		@Override
		public void postStep(SimulationStatus status) {
			if (!Double.isNaN(changeTime) || status.getSimulationTime() < 1.0) {
				return;
			}
			changeTime = status.getSimulationTime();
			NoseCone nose = find(status.getConfiguration().getRocket(), NoseCone.class);
			nose.setOverrideMass(nose.getComponentMass() + 0.1);
			nose.setMassOverridden(true);
		}
	}

	@Test
	public void testSimulationSeesAMassChangedByAListener() throws Exception {
		OpenRocketDocument doc = new GeneralRocketLoader(new File(FILE)).load();
		Simulation sim = doc.getSimulations().get(0);
		AddNoseMass.changeTime = Double.NaN;
		sim.simulate(new AddNoseMass());

		FlightDataBranch branch = sim.getSimulatedData().getBranch(0);
		List<Double> time = branch.get(FlightDataType.TYPE_TIME);
		List<Double> mass = branch.get(FlightDataType.TYPE_MASS);
		int changed = time.indexOf(AddNoseMass.changeTime);
		// the motor has burnt out, so only the nose cone changes the mass between a row before and one after
		assertEquals(mass.get(changed - 1) + 0.1, mass.get(changed + 1), 1e-9);
	}
}
