package info.openrocket.core.simulation;

import java.util.List;
import java.util.Map;

import info.openrocket.core.rocketcomponent.BoxBounded;
import info.openrocket.core.rocketcomponent.FlightConfiguration;
import info.openrocket.core.rocketcomponent.InstanceContext;
import info.openrocket.core.rocketcomponent.LaunchLug;
import info.openrocket.core.rocketcomponent.RailButton;
import info.openrocket.core.rocketcomponent.RocketComponent;
import info.openrocket.core.util.BoundingBox;

/**
 * Where a rocket's launch guides (launch lugs and rail buttons) sit relative to its tail.
 * <p>
 * The simulation takes the rocket to leave the launch guide when it has travelled the launch rod length set in the
 * simulation options, as from a tower. On a rod or a rail the rocket is released earlier, when its aft-most guide
 * passes the top of the rod or rail: after the rod length less the distance from the tail to that guide. This is
 * reported so that the user can enter that length; the simulation does not apply it, because it cannot know which
 * launcher the rocket is flown from.
 */
public final class LaunchGuides {

	private LaunchGuides() {
	}

	/**
	 * The distance from the aft end of the rocket to the aft edge of its aft-most launch lug or rail button, among
	 * the active components of the configuration.
	 *
	 * @param configuration the flight configuration
	 * @return the distance in meters (0 when a guide is at the tail), or NaN if the rocket has no launch guides
	 */
	public static double aftGuideToTail(FlightConfiguration configuration) {
		double aftGuide = Double.NaN;
		for (Map.Entry<RocketComponent, java.util.ArrayList<InstanceContext>> entry :
				configuration.getActiveInstances().entrySet()) {
			RocketComponent component = entry.getKey();
			if (!(component instanceof LaunchLug || component instanceof RailButton)) {
				continue;
			}
			BoundingBox instanceBounds = ((BoxBounded) component).getInstanceBoundingBox();
			List<InstanceContext> contexts = entry.getValue();
			for (InstanceContext context : contexts) {
				double aft = instanceBounds.transform(context.transform).max.getX();
				if (Double.isNaN(aftGuide) || aft > aftGuide) {
					aftGuide = aft;
				}
			}
		}
		if (Double.isNaN(aftGuide)) {
			return Double.NaN;
		}
		double tail = configuration.getBoundingBoxAerodynamic().max.getX();
		return Math.max(0, tail - aftGuide);
	}
}
