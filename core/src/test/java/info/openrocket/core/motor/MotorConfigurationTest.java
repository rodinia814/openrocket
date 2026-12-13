package info.openrocket.core.motor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import info.openrocket.core.rocketcomponent.FlightConfigurationId;
import info.openrocket.core.rocketcomponent.InnerTube;
import info.openrocket.core.util.BaseTestCase;

public class MotorConfigurationTest extends BaseTestCase {

	/**
	 * Reset ignition (useDefaultIgnition) must make a configuration follow the mount's default ignition again,
	 * not leave an explicit "automatic, 0 s" override.
	 */
	@Test
	public void testUseDefaultIgnitionTakesTheMountDefault() {
		InnerTube mount = new InnerTube();
		mount.setMotorMount(true);
		MotorConfiguration defaultConfig = mount.getDefaultMotorConfig();
		defaultConfig.setIgnitionEvent(IgnitionEvent.BURNOUT);
		defaultConfig.setIgnitionDelay(0.5);

		FlightConfigurationId fcid = new FlightConfigurationId();
		MotorConfiguration config = new MotorConfiguration(mount, fcid, defaultConfig);
		mount.setMotorConfig(config, fcid);
		config.setIgnitionEvent(IgnitionEvent.LAUNCH);
		config.setIgnitionDelay(1.0);
		assertTrue(config.hasIgnitionOverride());

		config.useDefaultIgnition();

		assertFalse(config.hasIgnitionOverride());
		assertEquals(IgnitionEvent.BURNOUT, config.getIgnitionEvent());
		assertEquals(0.5, config.getIgnitionDelay(), 0);
	}
}
