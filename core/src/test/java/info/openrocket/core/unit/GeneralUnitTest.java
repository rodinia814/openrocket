package info.openrocket.core.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.time.Duration;

import org.junit.jupiter.api.Test;

public class GeneralUnitTest {

	@Test
	public void testRoundFiniteValues() {
		GeneralUnit unit = new GeneralUnit(1, "m");
		assertEquals(1.2, unit.round(1.23), 0);
		assertEquals(12, unit.round(12.34), 0);
		assertEquals(120, unit.round(123), 0);
		assertEquals(-1.2, unit.round(-1.23), 0);
	}

	@Test
	public void testRoundInfiniteValues() {
		GeneralUnit unit = new GeneralUnit(1, "m");
		assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
			assertEquals(Double.POSITIVE_INFINITY, unit.round(Double.POSITIVE_INFINITY), 0);
			assertEquals(Double.NEGATIVE_INFINITY, unit.round(Double.NEGATIVE_INFINITY), 0);
		});
	}

	@Test
	public void testRoundNaN() {
		assertEquals(Double.NaN, new GeneralUnit(1, "m").round(Double.NaN), 0);
	}
}
