package info.openrocket.core.models.atmosphere;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * A launch site below sea level (Dead Sea, Death Valley): the given temperature and pressure are those at the site,
 * and the air above it follows the model's lapse from there, as for a site above sea level: temperature linear in
 * geopotential altitude from the site to the 11 km ISA layer, pressure from the barometric formula.
 */
public class BelowSeaLevelSiteTest {
	private static final double EARTH_RADIUS = 6356766.0;
	private static final double G = 9.80665;

	private static double geopotential(double geometric) {
		return EARTH_RADIUS * geometric / (EARTH_RADIUS + geometric);
	}

	@ParameterizedTest
	@CsvSource({ "-400, 300, 106000, 0", "-400, 300, 106000, 400", "-400, 300, 106000, 1000",
			"-86, 320, 102300, 300", "-430, 295, 106700, 150" })
	public void testConditionsAboveSite(double siteAltitude, double siteTemperature, double sitePressure,
			double heightAboveSite) {
		ExtendedISAModel model = new ExtendedISAModel(siteAltitude, siteTemperature, sitePressure, 0);

		final double hSite = geopotential(siteAltitude);
		final double h = geopotential(siteAltitude + heightAboveSite);
		final double lapse = (216.65 - siteTemperature) / (11000 - hSite);
		final double temperature = siteTemperature + lapse * (h - hSite);
		final double pressure = sitePressure
				* Math.pow(temperature / siteTemperature, -G / (lapse * AtmosphericConditions.R));

		AtmosphericConditions conditions = model.getConditions(siteAltitude + heightAboveSite);
		// the model interpolates linearly between levels 500 m apart in geometric altitude, while the temperature
		// is linear in geopotential altitude: 1 mK and 0.05% cover that
		assertEquals(temperature, conditions.getTemperature(), 1e-3);
		assertEquals(pressure, conditions.getPressure(), 5e-4 * pressure);
	}
}
