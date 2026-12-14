package info.openrocket.swing.gui.simulation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;

import org.junit.jupiter.api.Test;

import info.openrocket.core.models.wind.MultiLevelPinkNoiseWindModel;
import info.openrocket.core.models.wind.MultiLevelPinkNoiseWindModel.LevelWindModel;
import info.openrocket.core.unit.DegreeUnit;
import info.openrocket.core.unit.UnitGroup;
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

	@Test
	public void testFailedImportKeepsTheLevels() throws IOException {
		MultiLevelPinkNoiseWindModel model = new MultiLevelPinkNoiseWindModel();
		MultiLevelWindTable table = new MultiLevelWindTable(model);
		table.addRow();
		table.addRow();
		List<Double> before = altitudes(model);
		assertEquals(3, before.size());

		File file = File.createTempFile("windlevels", ".csv");
		file.deleteOnExit();
		Files.write(file.toPath(), List.of("altitude,speed,direction", "0,abc,90"));
		assertThrows(IllegalArgumentException.class, () -> table.importLevels(file, ",", "altitude", "speed",
				"direction", "", UnitGroup.UNITS_DISTANCE.getSIUnit(), UnitGroup.UNITS_WINDSPEED.getSIUnit(),
				new DegreeUnit(), UnitGroup.UNITS_WINDSPEED.getSIUnit(), true));

		assertEquals(before, altitudes(model));
		assertEquals(3, deleteButtons(table.getRowsPanel()).size());
	}

	private static List<Double> altitudes(MultiLevelPinkNoiseWindModel model) {
		List<Double> altitudes = new ArrayList<>();
		for (LevelWindModel level : model.getLevels()) {
			altitudes.add(level.getAltitude());
		}
		return altitudes;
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
