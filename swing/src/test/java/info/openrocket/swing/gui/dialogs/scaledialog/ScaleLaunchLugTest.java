package info.openrocket.swing.gui.dialogs.scaledialog;

import info.openrocket.core.rocketcomponent.LaunchLug;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Unit tests for the scaling logic of the LaunchLug component.
 * A launch lug must still fit the launch rod, so only the separation of its instances scales.
 */
public class ScaleLaunchLugTest extends ScaleDialogBaseTest {

    @Test
    public void testDimensionsKeepTheirSize() throws Exception {
        for (double multiplier : new double[] {0.5, 1.5}) {
            LaunchLug lug = new LaunchLug();
            lug.setLength(0.04);
            lug.setOuterRadius(0.004);
            lug.setThickness(0.0005);

            scaleMethod.invoke(dialogInstance, lug, multiplier, false);
            scaleOffsetMethod.invoke(dialogInstance, lug, multiplier, false);

            assertEquals(0.04, lug.getLength(), 1e-9);
            assertEquals(0.004, lug.getOuterRadius(), 1e-9);
            assertEquals(0.0005, lug.getThickness(), 1e-9);
        }
    }

    @Test
    public void testInstanceSeparationScalesWithOffsets() throws Exception {
        LaunchLug lug = new LaunchLug();
        lug.setInstanceCount(2);
        lug.setInstanceSeparation(0.1);

        scaleOffsetMethod.invoke(dialogInstance, lug, 2.0, false);
        assertEquals(0.2, lug.getInstanceSeparation(), 1e-9);

        // Only with the offsets: scaling the dimensions alone leaves it
        scaleMethod.invoke(dialogInstance, lug, 0.5, false);
        assertEquals(0.2, lug.getInstanceSeparation(), 1e-9);
    }

    @Test
    public void testOverridesKeepTheirValues() throws Exception {
        LaunchLug lug = new LaunchLug();
        lug.setMassOverridden(true);
        lug.setOverrideMass(0.003);

        scaleOffsetMethod.invoke(dialogInstance, lug, 2.0, true);

        assertEquals(0.003, lug.getOverrideMass(), 1e-9);
    }
}
