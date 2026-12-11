package info.openrocket.core.simulation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import info.openrocket.core.document.OpenRocketDocument;
import info.openrocket.core.document.Simulation;
import info.openrocket.core.document.StorageOptions;
import info.openrocket.core.file.GeneralRocketLoader;
import info.openrocket.core.file.openrocket.ExampleFilesTest;
import info.openrocket.core.file.openrocket.OpenRocketSaver;
import info.openrocket.core.logging.ErrorSet;
import info.openrocket.core.logging.WarningSet;

/**
 * Orientation theta is the angle of the rocket's axis above the horizon (90 degrees on a vertical launch guide), an
 * elevation, not a zenith angle (which would be 0 there). Its label must say so, and files that stored the column
 * under its former name must still load it as theta.
 */
public class OrientationThetaTest {
	private static final String FILE = "src/main/resources/datafiles/examples/A simple model rocket.ork";

	@TempDir
	Path tempDir;

	@BeforeAll
	public static void setUp() throws Exception {
		ExampleFilesTest.setUp();
	}

	@AfterAll
	public static void tearDown() {
		ExampleFilesTest.tearDown();
	}

	private static Simulation simulated() throws Exception {
		OpenRocketDocument doc = new GeneralRocketLoader(new File(FILE)).load();
		Simulation sim = doc.getSimulations().get(0);
		sim.getOptions().setLaunchRodAngle(0);
		sim.simulate();
		return sim;
	}

	@Test
	public void testThetaIsElevationAndLabelledSo() throws Exception {
		FlightDataBranch branch = simulated().getSimulatedData().getBranch(0);
		assertEquals(Math.PI / 2, branch.get(FlightDataType.TYPE_ORIENTATION_THETA).get(0), 1e-9,
				"on a vertical guide the axis is 90 degrees above the horizon");
		// read from the English messages themselves: FlightDataType takes its names from whichever translator
		// was installed when it was first loaded, which depends on the tests run before
		String label = java.util.ResourceBundle.getBundle("l10n.messages", java.util.Locale.ROOT)
				.getString("FlightDataType.TYPE_ORIENTATION_THETA");
		assertTrue(label.contains("elevation") && !label.contains("zenith"), label);
	}

	/** Files saved before columns were stored by key name them in the language they were saved in. */
	@ParameterizedTest
	@ValueSource(strings = { "Vertical orientation (zenith)", "Orientation verticale (zénith)",
			"\u5782\u76F4\u65B9\u5411\uFF08\u5929\u9802\u89D2\uFF09" /* Japanese */ })
	public void testFormerNameLoadsAsTheta(String formerName) throws Exception {
		OpenRocketDocument doc = new GeneralRocketLoader(new File(FILE)).load();
		doc.getSimulations().get(0).simulate();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		StorageOptions options = new StorageOptions();
		options.setSaveSimulationData(true);
		new OpenRocketSaver().save(out, doc, options, new WarningSet(), new ErrorSet());
		String xml = out.toString(StandardCharsets.UTF_8);
		String key = FlightDataType.TYPE_ORIENTATION_THETA.getSaveKey();
		String column = "(?<=[\",])" + java.util.regex.Pattern.quote(key) + "(?=[\",])";
		assertTrue(java.util.regex.Pattern.compile(column).matcher(xml).find(), "saved file stores theta as " + key);
		xml = xml.replaceAll(column, java.util.regex.Matcher.quoteReplacement(formerName));

		File file = tempDir.resolve("legacy.ork").toFile();
		Files.writeString(file.toPath(), xml, StandardCharsets.UTF_8);
		FlightDataBranch branch = new GeneralRocketLoader(file).load().getSimulations().get(0).getSimulatedData()
				.getBranch(0);
		assertNotNull(branch.get(FlightDataType.TYPE_ORIENTATION_THETA), formerName);
	}
}
