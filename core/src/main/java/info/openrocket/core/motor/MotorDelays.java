package info.openrocket.core.motor;

import java.util.ArrayList;
import java.util.List;

/**
 * Parses a motor's list of ejection delays, the same way for every source (motor database, RASP and RockSim files).
 */
public final class MotorDelays {

	/** Any delay this long or longer (in seconds) is interpreted as a plugged motor. */
	public static final double PLUGGED_DELAY_LIMIT = 90;

	private MotorDelays() {
	}

	/**
	 * Parse a delay list such as "4,6,8", "4-6-P" or "5-1000". Delays are separated by commas or dashes; "P" or
	 * "plugged" and any delay of {@link #PLUGGED_DELAY_LIMIT} seconds or more are {@link Motor#PLUGGED_DELAY}.
	 * Other entries that are not numbers (e.g. "S", "M", "L" for hybrid motors, or "None") are skipped, and each delay
	 * is listed once, in the order given.
	 *
	 * @param delays the delay list, may be null
	 * @return the delays in seconds
	 */
	public static double[] parse(String delays) {
		if (delays == null || delays.trim().isEmpty()) {
			return new double[0];
		}
		// Split on commas or dashes — legacy databases used dashes as separators
		List<Double> result = new ArrayList<>();
		for (String part : delays.split("[,\\-]+")) {
			String trimmed = part.trim();
			double delay;
			if (trimmed.equalsIgnoreCase("P") || trimmed.equalsIgnoreCase("plugged")) {
				delay = Motor.PLUGGED_DELAY;
			} else {
				try {
					delay = Double.parseDouble(trimmed);
				} catch (NumberFormatException e) {
					continue;
				}
				// A very long delay (e.g. 99, 100 or 1000 s) denotes a plugged motor
				if (delay >= PLUGGED_DELAY_LIMIT) {
					delay = Motor.PLUGGED_DELAY;
				}
			}
			if (!result.contains(delay)) {
				result.add(delay);
			}
		}
		return result.stream().mapToDouble(Double::doubleValue).toArray();
	}
}
