package info.openrocket.core.simulation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import info.openrocket.core.rocketcomponent.AxialStage;
import info.openrocket.core.rocketcomponent.BodyTube;
import info.openrocket.core.rocketcomponent.LaunchLug;
import info.openrocket.core.rocketcomponent.NoseCone;
import info.openrocket.core.rocketcomponent.RailButton;
import info.openrocket.core.rocketcomponent.Rocket;
import info.openrocket.core.rocketcomponent.Transition;
import info.openrocket.core.rocketcomponent.position.AxialMethod;
import info.openrocket.core.util.BaseTestCase;

/**
 * The distance from the tail to the aft edge of the aft-most launch guide, against positions worked out by hand: a
 * 0.1 m nose and a 0.5 m body tube put the tail at x = 0.6 m.
 */
public class LaunchGuidesTest extends BaseTestCase {

	private static Rocket rocket(BodyTube body) {
		Rocket rocket = new Rocket();
		AxialStage stage = new AxialStage();
		rocket.addChild(stage);
		stage.addChild(new NoseCone(Transition.Shape.OGIVE, 0.1, 0.02));
		stage.addChild(body);
		rocket.enableEvents();
		return rocket;
	}

	private static LaunchLug lug(double offsetFromBodyTop) {
		LaunchLug lug = new LaunchLug();
		lug.setLength(0.05);
		lug.setAxialMethod(AxialMethod.TOP);
		lug.setAxialOffset(offsetFromBodyTop);
		return lug;
	}

	@Test
	public void testNoGuides() {
		Rocket rocket = rocket(new BodyTube(0.5, 0.02));
		assertTrue(Double.isNaN(LaunchGuides.aftGuideToTail(rocket.getSelectedConfiguration())));
	}

	@Test
	public void testAftMostLug() {
		BodyTube body = new BodyTube(0.5, 0.02);
		body.addChild(lug(0.05)); // 0.15 to 0.20 m
		body.addChild(lug(0.20)); // 0.30 to 0.35 m
		Rocket rocket = rocket(body);
		assertEquals(0.25, LaunchGuides.aftGuideToTail(rocket.getSelectedConfiguration()), 1e-9);
	}

	@Test
	public void testLugAtTail() {
		BodyTube body = new BodyTube(0.5, 0.02);
		body.addChild(lug(0.45)); // 0.55 to 0.60 m
		Rocket rocket = rocket(body);
		assertEquals(0, LaunchGuides.aftGuideToTail(rocket.getSelectedConfiguration()), 1e-9);
	}

	@Test
	public void testRailButtonsAndLug() {
		BodyTube body = new BodyTube(0.5, 0.02);
		body.addChild(lug(0.05)); // 0.15 to 0.20 m
		RailButton buttons = new RailButton();
		buttons.setOuterDiameter(0.01);
		buttons.setInstanceCount(2);
		buttons.setInstanceSeparation(0.2);
		buttons.setAxialMethod(AxialMethod.TOP);
		buttons.setAxialOffset(0.1); // centres at 0.2 and 0.4 m, aft edge 0.405 m
		body.addChild(buttons);
		Rocket rocket = rocket(body);
		assertEquals(0.195, LaunchGuides.aftGuideToTail(rocket.getSelectedConfiguration()), 1e-9);
	}
}
