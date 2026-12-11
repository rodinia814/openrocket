package info.openrocket.core.file.motor;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import java.io.StringReader;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.google.inject.Guice;

import info.openrocket.core.ServicesForTesting;
import info.openrocket.core.motor.Motor;
import info.openrocket.core.motor.ThrustCurveMotor;
import info.openrocket.core.plugin.PluginModule;
import info.openrocket.core.startup.Application;

/**
 * The ejection delays listed for a motor mean the same whichever file format they come from, as in the motor
 * database: a list of delays separated by commas or dashes, "P" or "plugged" for a plugged motor, and any delay of
 * 90 s or more (files use 99, 100 or 1000 for "no delay charge") also meaning plugged. Decimal delays are kept.
 */
public class MotorDelayParsingTest {
	private static final double P = Motor.PLUGGED_DELAY;

	@BeforeAll
	public static void setup() {
		Application.setInjector(Guice.createInjector(new ServicesForTesting(), new PluginModule()));
	}

	private static double[] rasp(String delays) throws Exception {
		String eng = "; test\nD9W 24 70 " + delays + " 0.0101 0.045 AT\n0.1 13.7\n1.0 8.0\n1.9 0\n;\n";
		List<ThrustCurveMotor.Builder> motors = new RASPMotorLoader().load(new StringReader(eng), "test.eng");
		return motors.get(0).build().getStandardDelays();
	}

	private static double[] rse(String delays) throws Exception {
		String xml = "<engine-database><engine-list>"
				+ "<engine mfg=\"AeroTech\" code=\"K550W\" Type=\"reloadable\" dia=\"54\" len=\"326\" initWt=\"1450\""
				+ " propWt=\"720\" delays=\"" + delays + "\" auto-calc-mass=\"1\" auto-calc-cg=\"1\"><data>"
				+ "<eng-data t=\"0.0\" f=\"0.0\" m=\"1450\" cg=\"163\"/>"
				+ "<eng-data t=\"0.5\" f=\"550.0\" m=\"1100\" cg=\"163\"/>"
				+ "<eng-data t=\"2.0\" f=\"0.0\" m=\"730\" cg=\"163\"/>"
				+ "</data></engine></engine-list></engine-database>";
		List<ThrustCurveMotor.Builder> motors = new RockSimMotorLoader().load(new StringReader(xml), "test.rse");
		return motors.get(0).build().getStandardDelays();
	}

	private static double[] expected(String list) {
		if (list.isEmpty()) {
			return new double[0];
		}
		String[] parts = list.split(" ");
		double[] values = new double[parts.length];
		for (int i = 0; i < parts.length; i++) {
			values[i] = parts[i].equals("P") ? P : Double.parseDouble(parts[i]);
		}
		return values;
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = { "4-7|4 7", "5-1000|5 P", "100|P", "3-6.5|3 6.5", "P|P", "0-3-5|0 3 5",
			"None|" })
	public void testRaspDelays(String delays, String expectedDelays) throws Exception {
		assertArrayEquals(expected(expectedDelays == null ? "" : expectedDelays), rasp(delays));
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = { "6,10,14|6 10 14", "4,P|4 P", "P|P", "5,1000|5 P", "3.5,7|3.5 7" })
	public void testRseDelays(String delays, String expectedDelays) throws Exception {
		assertArrayEquals(expected(expectedDelays), rse(delays));
	}
}
