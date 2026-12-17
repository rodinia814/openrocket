package info.openrocket.core.simulation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import info.openrocket.core.rocketcomponent.AxialStage;
import info.openrocket.core.rocketcomponent.BodyTube;
import info.openrocket.core.rocketcomponent.LaunchLug;
import info.openrocket.core.rocketcomponent.NoseCone;
import info.openrocket.core.rocketcomponent.RailButton;
import info.openrocket.core.rocketcomponent.Rocket;
import info.openrocket.core.rocketcomponent.Transition;
import info.openrocket.core.rocketcomponent.position.AxialMethod;
import info.openrocket.core.simulation.LaunchGuides.Launcher;
import info.openrocket.core.util.BaseTestCase;

/**
 * The launcher a design is made for and the guide whose leaving releases the rocket, against positions worked out by
 * hand: a 0.1 m nose and a 0.5 m body tube put the tail at x = 0.6 m.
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

	private static RailButton buttons(int count, double offsetFromBodyTop) {
		RailButton buttons = new RailButton();
		buttons.setOuterDiameter(0.01);
		buttons.setInstanceCount(count);
		buttons.setInstanceSeparation(0.2);
		buttons.setAxialMethod(AxialMethod.TOP);
		buttons.setAxialOffset(offsetFromBodyTop);
		return buttons;
	}

	private static void check(BodyTube body, Launcher launcher, double releaseOffset, boolean singleButton) {
		LaunchGuides guides = LaunchGuides.of(rocket(body).getSelectedConfiguration());
		assertEquals(launcher, guides.getLauncher());
		assertEquals(releaseOffset, guides.getReleaseOffset(), 1e-9);
		assertEquals(singleButton, guides.isSingleButton());
	}

	@Test
	public void testNoGuidesIsATower() {
		check(new BodyTube(0.5, 0.02), Launcher.TOWER, 0, false);
	}

	@Test
	public void testLastLugReleasesFromARod() {
		BodyTube body = new BodyTube(0.5, 0.02);
		body.addChild(lug(0.05)); // 0.15 to 0.20 m
		body.addChild(lug(0.20)); // 0.30 to 0.35 m
		check(body, Launcher.ROD, 0.25, false);
	}

	@Test
	public void testLugAtTail() {
		BodyTube body = new BodyTube(0.5, 0.02);
		body.addChild(lug(0.45)); // 0.55 to 0.60 m
		check(body, Launcher.ROD, 0, false);
	}

	@Test
	public void testSecondButtonFromTheBottomReleasesFromARail() {
		BodyTube body = new BodyTube(0.5, 0.02);
		body.addChild(buttons(2, 0.1)); // centers at 0.2 and 0.4 m: the upper one's aft edge at 0.205 m
		check(body, Launcher.RAIL, 0.395, false);
	}

	@Test
	public void testThreeButtonsOfTwoComponents() {
		BodyTube body = new BodyTube(0.5, 0.02);
		body.addChild(buttons(2, 0.1)); // centers at 0.2 and 0.4 m
		body.addChild(buttons(1, 0.45)); // center at 0.55 m: the second from the bottom is at 0.4 m, aft edge 0.405 m
		check(body, Launcher.RAIL, 0.195, false);
	}

	@Test
	public void testSingleButton() {
		BodyTube body = new BodyTube(0.5, 0.02);
		body.addChild(buttons(1, 0.1)); // center at 0.2 m, aft edge 0.205 m
		check(body, Launcher.RAIL, 0.395, true);
	}

	@Test
	public void testButtonsSideBySideCountAsOne() {
		BodyTube body = new BodyTube(0.5, 0.02);
		body.addChild(buttons(1, 0.1));
		RailButton opposite = buttons(1, 0.1);
		opposite.setAngleOffset(0);
		body.addChild(opposite);
		check(body, Launcher.RAIL, 0.395, true);
	}

	@Test
	public void testButtonsWinOverLugs() {
		BodyTube body = new BodyTube(0.5, 0.02);
		body.addChild(lug(0.45));
		body.addChild(buttons(2, 0.1));
		check(body, Launcher.RAIL, 0.395, false);
	}

	@Test
	public void testGuidedTravel() {
		BodyTube body = new BodyTube(0.5, 0.02);
		body.addChild(lug(0.20)); // 0.25 m above the tail
		LaunchGuides guides = LaunchGuides.of(rocket(body).getSelectedConfiguration());
		assertEquals(0.75, guides.getGuidedTravel(1), 1e-9);
		assertEquals(0, guides.getGuidedTravel(0.2), 1e-9);
	}
}
