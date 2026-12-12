package info.openrocket.swing.gui.dialogs.scaledialog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import info.openrocket.core.rocketcomponent.BodyTube;
import info.openrocket.core.rocketcomponent.TubeFinSet;

/**
 * Unit tests for the scaling of a tube fin set, whose dimensions used not to scale at all.
 */
public class ScaleTubeFinSetTest extends ScaleDialogBaseTest {

    private static final double DELTA = 1e-9;

    @Test
    void testDimensionsScaleUp() throws Exception {
        TubeFinSet fins = new TubeFinSet();
        fins.setLength(0.1);
        fins.setOuterRadius(0.01);
        fins.setThickness(0.002);

        scaleMethod.invoke(dialogInstance, fins, 2.0, false);

        assertEquals(0.2, fins.getLength(), DELTA);
        assertEquals(0.02, fins.getOuterRadius(), DELTA);
        assertEquals(0.004, fins.getThickness(), DELTA);
    }

    @Test
    void testDimensionsScaleDownKeepTheThickness() throws Exception {
        // Shrinking the outer radius first would clamp the thickness to it before it was scaled
        TubeFinSet fins = new TubeFinSet();
        fins.setLength(0.1);
        fins.setOuterRadius(0.01);
        fins.setThickness(0.008);

        scaleMethod.invoke(dialogInstance, fins, 0.5, false);

        assertEquals(0.05, fins.getLength(), DELTA);
        assertEquals(0.005, fins.getOuterRadius(), DELTA);
        assertEquals(0.004, fins.getThickness(), DELTA);
    }

    @Test
    void testAutomaticOuterRadiusStaysAutomatic() throws Exception {
        BodyTube body = new BodyTube();
        TubeFinSet fins = new TubeFinSet();
        body.addChild(fins);
        fins.setOuterRadiusAutomatic(true);
        fins.setThickness(0.001);

        scaleMethod.invoke(dialogInstance, fins, 2.0, false);

        assertTrue(fins.isOuterRadiusAutomatic());
        assertEquals(0.002, fins.getThickness(), DELTA);
    }
}
