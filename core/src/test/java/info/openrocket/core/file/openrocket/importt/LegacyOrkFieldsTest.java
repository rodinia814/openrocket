package info.openrocket.core.file.openrocket.importt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import info.openrocket.core.document.OpenRocketDocument;
import info.openrocket.core.file.GeneralRocketLoader;
import info.openrocket.core.logging.Warning;
import info.openrocket.core.rocketcomponent.BodyTube;
import info.openrocket.core.rocketcomponent.Bulkhead;
import info.openrocket.core.util.BaseTestCase;

/**
 * Reader fields that only older files contain ({@link OrkFieldCoverageTest#LEGACY_ONLY}): the single
 * {@code overridesubcomponents} flag of OpenRocket 15.03, which sets all three subcomponent override flags, and a
 * bulkhead's inner radius, which is accepted and ignored (a bulkhead is solid).
 */
public class LegacyOrkFieldsTest extends BaseTestCase {

	static final String LEGACY = """
			<?xml version='1.0' encoding='utf-8'?>
			<openrocket version="1.0" creator="handwritten legacy fixture">
			  <rocket>
			    <name>Legacy fields</name>
			    <subcomponents>
			      <stage>
			        <name>Sustainer</name>
			        <subcomponents>
			          <bodytube>
			            <name>Body tube</name>
			            <length>0.3</length>
			            <radius>0.0125</radius>
			            <thickness>0.0005</thickness>
			            <overridemass>0.05</overridemass>
			            <overridesubcomponents>true</overridesubcomponents>
			            <subcomponents>
			              <bulkhead>
			                <name>Bulkhead</name>
			                <length>0.003</length>
			                <outerradius>auto</outerradius>
			                <innerradius>0.005</innerradius>
			              </bulkhead>
			            </subcomponents>
			          </bodytube>
			        </subcomponents>
			      </stage>
			    </subcomponents>
			  </rocket>
			</openrocket>
			""";

	@TempDir
	Path tempDir;

	@Test
	public void testLegacyFields() throws Exception {
		File file = tempDir.resolve("legacy.ork").toFile();
		Files.writeString(file.toPath(), LEGACY, StandardCharsets.UTF_8);
		GeneralRocketLoader loader = new GeneralRocketLoader(file);
		OpenRocketDocument doc = loader.load();

		for (Warning w : loader.getWarnings()) {
			assertTrue(!w.toString().contains("Unknown parameter"), "unexpected warning: " + w);
		}
		BodyTube body = (BodyTube) doc.getRocket().getChild(0).getChild(0);
		assertTrue(body.isSubcomponentsOverriddenMass());
		assertTrue(body.isSubcomponentsOverriddenCG());
		assertTrue(body.isSubcomponentsOverriddenCD());
		Bulkhead bulkhead = (Bulkhead) body.getChild(0);
		assertEquals(0, bulkhead.getInnerRadius(), 0);
	}
}
