package info.openrocket.swing.gui.simulation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.List;

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import info.openrocket.swing.gui.components.FieldSeparatorComboBox;
import info.openrocket.swing.util.BaseTestCase;

/**
 * Tests the separator the wind level import settings give.
 */
public class CSVImportSettingsDialogTest extends BaseTestCase {

	@Test
	public void testSpaceAndTabGiveTheCharacters() throws Exception {
		assumeFalse(GraphicsEnvironment.isHeadless(), "A display is required to construct the dialog");
		List<String> separators = new ArrayList<>();
		SwingUtilities.invokeAndWait(() -> {
			CSVImportSettingsDialog dialog = new CSVImportSettingsDialog(null);
			try {
				FieldSeparatorComboBox combo = find(dialog.getContentPane());
				for (char c : new char[] { ' ', '\t', ';' }) {
					combo.setSeparatorChar(c);
					separators.add(dialog.getSeparator());
				}
			} finally {
				dialog.dispose();
			}
		});
		assertEquals(List.of(" ", "\t", ";"), separators);
	}

	private static FieldSeparatorComboBox find(Container container) {
		for (Component c : container.getComponents()) {
			if (c instanceof FieldSeparatorComboBox combo) {
				return combo;
			} else if (c instanceof Container child) {
				FieldSeparatorComboBox found = find(child);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}
}
