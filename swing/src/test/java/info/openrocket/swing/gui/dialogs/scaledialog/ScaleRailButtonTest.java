package info.openrocket.swing.gui.dialogs.scaledialog;

import info.openrocket.core.rocketcomponent.RailButton;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Unit tests for the scaling logic of the RailButton component.
 * A rail button must still fit the launch rail, so only the separation of its instances scales.
 */
public class ScaleRailButtonTest extends ScaleDialogBaseTest {

    private static final double DELTA = 1e-6;

    @Test
    void testDimensionsKeepTheirSize() throws Exception {
        for (double multiplier : new double[] {2.0, 0.5}) {
            RailButton button = new RailButton();
            button.setOuterDiameter(0.010);
            button.setInnerDiameter(0.005);
            button.setTotalHeight(0.020);
            button.setBaseHeight(0.008);
            button.setFlangeHeight(0.004);
            button.setScrewHeight(0.006);

            scaleMethod.invoke(dialogInstance, button, multiplier, false);
            scaleOffsetMethod.invoke(dialogInstance, button, multiplier, false);

            assertEquals(0.010, button.getOuterDiameter(), DELTA);
            assertEquals(0.005, button.getInnerDiameter(), DELTA);
            assertEquals(0.020, button.getTotalHeight(), DELTA);
            assertEquals(0.008, button.getBaseHeight(), DELTA);
            assertEquals(0.004, button.getFlangeHeight(), DELTA);
            assertEquals(0.006, button.getScrewHeight(), DELTA);
        }
    }

    @Test
    void testInstanceSeparationScalesWithOffsets() throws Exception {
        RailButton button = new RailButton();
        button.setInstanceSeparation(0.500);

        scaleOffsetMethod.invoke(dialogInstance, button, 1.5, false);
        assertEquals(0.750, button.getInstanceSeparation(), DELTA);

        scaleMethod.invoke(dialogInstance, button, 0.5, false);
        assertEquals(0.750, button.getInstanceSeparation(), DELTA);
    }

    @Test
    void testOverridesKeepTheirValues() throws Exception {
        RailButton button = new RailButton();
        button.setMassOverridden(true);
        button.setOverrideMass(0.002);
        button.setCGOverridden(true);
        button.setOverrideCGX(0.004);

        scaleOffsetMethod.invoke(dialogInstance, button, 2.0, true);

        assertEquals(0.002, button.getOverrideMass(), DELTA);
        assertEquals(0.004, button.getOverrideCGX(), DELTA);
    }
}
