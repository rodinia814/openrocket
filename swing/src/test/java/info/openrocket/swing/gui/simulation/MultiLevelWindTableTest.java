package info.openrocket.swing.gui.simulation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;

import org.junit.jupiter.api.Test;

import info.openrocket.core.models.wind.MultiLevelPinkNoiseWindModel;
import info.openrocket.core.models.wind.MultiLevelPinkNoiseWindModel.LevelWindModel;
import info.openrocket.swing.gui.util.Icons;
import info.openrocket.swing.util.BaseTestCase;

/**
 * Tests deleting rows of the multi-level wind table.
 */
public class MultiLevelWindTableTest extends BaseTestCase {

	@Test
	public void testDeleteRemovesOnlyThatRowsLevelWhenAltitudesMatch() {
		MultiLevelPinkNoiseWindModel model = new MultiLevelPinkNoiseWindModel();
		MultiLevelWindTable table = new MultiLevelWindTable(model);
		table.addRow();
		table.addRow();
		assertEquals(3, model.getLevels().size());

		// The table lets two rows share an altitude.
		LevelWindModel last = model.getLevels().get(2);
		last.setAltitude(model.getLevels().get(1).getAltitude());

		List<JButton> deleteButtons = deleteButtons(table.getRowsPanel());
		assertEquals(3, deleteButtons.size());
		deleteButtons.get(2).doClick();

		assertEquals(2, model.getLevels().size());
		assertEquals(2, deleteButtons(table.getRowsPanel()).size());
	}

	private static List<JButton> deleteButtons(Container container) {
		List<JButton> buttons = new ArrayList<>();
		for (Component c : container.getComponents()) {
			if (c instanceof JButton button && button.getIcon() == Icons.EDIT_DELETE) {
				buttons.add(button);
			} else if (c instanceof Container child) {
				buttons.addAll(deleteButtons(child));
			}
		}
		return buttons;
	}
}
