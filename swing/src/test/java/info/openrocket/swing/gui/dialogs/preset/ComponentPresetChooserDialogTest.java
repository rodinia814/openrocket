package info.openrocket.swing.gui.dialogs.preset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import info.openrocket.core.rocketcomponent.AxialStage;
import info.openrocket.core.rocketcomponent.BodyTube;
import info.openrocket.core.rocketcomponent.NoseCone;
import info.openrocket.core.rocketcomponent.Rocket;
import info.openrocket.core.rocketcomponent.Transition;
import info.openrocket.swing.util.BaseTestCase;

public class ComponentPresetChooserDialogTest extends BaseTestCase {

	/**
	 * A flipped nose cone's base faces forward, so a preset's aft (base) diameter must match the aft end of the
	 * component in front of it, not that component's fore end.
	 */
	@Test
	public void flippedNoseConeMatchesThePreviousComponentsAftDiameter() {
		Rocket rocket = new Rocket();
		AxialStage stage = new AxialStage();
		rocket.addChild(stage);
		BodyTube tube = new BodyTube(0.2, 0.03, 0.001);
		Transition transition = new Transition();
		transition.setForeRadius(0.03);
		transition.setAftRadius(0.02);
		NoseCone tailCone = new NoseCone();
		tailCone.setFlipped(true);
		stage.addChild(tube);
		stage.addChild(transition);
		stage.addChild(tailCone);

		assertEquals(0.04, ComponentPresetChooserDialog.aftDiameterToMatch(tailCone), 1e-12);
		// The tube in front of the transition is matched by its fore end, as before.
		assertEquals(0.06, ComponentPresetChooserDialog.aftDiameterToMatch(tube), 1e-12);
		assertTrue(Double.isNaN(ComponentPresetChooserDialog.aftDiameterToMatch(new NoseCone())));
	}
}
