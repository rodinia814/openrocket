package info.openrocket.core.simulation;

import java.util.ArrayList;
import java.util.Collections;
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
 * How a rocket is guided at launch, from the launch lugs and rail buttons of its design, and how far it travels before
 * the guide lets it turn.
 * <ul>
 * <li>Rail buttons: a rail. A button can turn in the rail, so two are needed to hold the rocket's direction: it is
 * guided until the second button from the bottom leaves the rail. A lone button guides until it leaves.</li>
 * <li>Launch lugs and no rail buttons: a rod. A lug is a tube around the rod, so a single one holds the rocket's
 * direction: it is guided until the last lug leaves the rod.</li>
 * <li>Neither: a tower, which guides the rocket until its tail leaves.</li>
 * </ul>
 */
public final class LaunchGuides {

	public enum Launcher {
		TOWER, ROD, RAIL
	}

	/** Buttons closer together along the rocket than this (m) are side by side, and count as one. */
	private static final double SAME_STATION = 0.001;

	private final Launcher launcher;
	private final double releaseOffset;
	private final boolean singleButton;

	private LaunchGuides(Launcher launcher, double releaseOffset, boolean singleButton) {
		this.launcher = launcher;
		this.releaseOffset = releaseOffset;
		this.singleButton = singleButton;
	}

	/** The launch guides among the active components of the configuration. */
	public static LaunchGuides of(FlightConfiguration configuration) {
		List<Double> buttons = aftEdges(configuration, RailButton.class);
		List<Double> lugs = aftEdges(configuration, LaunchLug.class);
		if (buttons.isEmpty() && lugs.isEmpty()) {
			return new LaunchGuides(Launcher.TOWER, 0, false);
		}
		double tail = configuration.getBoundingBoxAerodynamic().max.getX();
		if (buttons.isEmpty()) {
			return new LaunchGuides(Launcher.ROD, Math.max(0, tail - lugs.get(0)), false);
		}
		double aftMost = buttons.get(0);
		for (double button : buttons) {
			if (aftMost - button > SAME_STATION) {
				return new LaunchGuides(Launcher.RAIL, Math.max(0, tail - button), false);
			}
		}
		return new LaunchGuides(Launcher.RAIL, Math.max(0, tail - aftMost), true);
	}

	/** The positions of the aft edges of every instance of the active components of a type, aft-most first. */
	private static List<Double> aftEdges(FlightConfiguration configuration, Class<? extends RocketComponent> type) {
		List<Double> edges = new ArrayList<>();
		for (Map.Entry<RocketComponent, ArrayList<InstanceContext>> entry :
				configuration.getActiveInstances().entrySet()) {
			if (!type.isInstance(entry.getKey())) {
				continue;
			}
			BoundingBox instanceBounds = ((BoxBounded) entry.getKey()).getInstanceBoundingBox();
			for (InstanceContext context : entry.getValue()) {
				edges.add(instanceBounds.transform(context.transform).max.getX());
			}
		}
		edges.sort(Collections.reverseOrder());
		return edges;
	}

	/** The launcher the design is made for. */
	public Launcher getLauncher() {
		return launcher;
	}

	/**
	 * The distance (m) from the rocket's aft end up to the aft edge of the guide whose leaving releases the rocket; 0
	 * for a tower.
	 */
	public double getReleaseOffset() {
		return releaseOffset;
	}

	/** Whether the rocket has rail buttons at only one place along its length, which cannot hold its direction. */
	public boolean isSingleButton() {
		return singleButton;
	}

	/**
	 * How far the rocket travels before it is released.
	 *
	 * @param length the length of the rod, rail or tower above the rocket's aft end (m)
	 */
	public double getGuidedTravel(double length) {
		return Math.max(0, length - releaseOffset);
	}
}
