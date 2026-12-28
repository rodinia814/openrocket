package info.openrocket.core.file.rocksim.export;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import info.openrocket.core.document.OpenRocketDocument;
import info.openrocket.core.document.OpenRocketDocumentFactory;
import info.openrocket.core.file.DocumentLoadingContext;
import info.openrocket.core.file.rocksim.importt.RockSimLoader;
import info.openrocket.core.file.rocksim.importt.RockSimTestBase;
import info.openrocket.core.rocketcomponent.BodyTube;
import info.openrocket.core.rocketcomponent.MassComponent;
import info.openrocket.core.rocketcomponent.RocketComponent;
import info.openrocket.core.rocketcomponent.Streamer;
import info.openrocket.core.rocketcomponent.position.AxialMethod;

/**
 * Parts that are exported to RockSim and imported again must come back the same.
 */
public class RockSimRoundTripExportTest extends RockSimTestBase {

	private static final double BODY_LENGTH = 0.5;
	private static final double BODY_RADIUS = 0.03;
	private static final double EPSILON = 1e-9;

	@Test
	public void streamerKeepsItsStripLength() throws Exception {
		Streamer streamer = new Streamer();
		final double stripLength = 1.4224;
		final double stripWidth = 0.0508;
		final double offsetFromFrontOfBody = 0.1;
		streamer.setStripLength(stripLength);
		streamer.setStripWidth(stripWidth);
		final double mass = streamer.getComponentMass();

		Streamer imported = (Streamer) roundTrip(streamer, offsetFromFrontOfBody);
		assertEquals(stripLength, imported.getStripLength(), EPSILON);
		assertEquals(stripWidth, imported.getStripWidth(), EPSILON);
		assertEquals(mass, imported.getComponentMass(), EPSILON);
	}

	@Test
	public void massComponentKeepsItsLocation() throws Exception {
		for (AxialMethod method : new AxialMethod[] { AxialMethod.TOP, AxialMethod.MIDDLE, AxialMethod.BOTTOM,
				AxialMethod.ABSOLUTE }) {
			final double massLength = 0.05;
			final double massValue = 0.1;
			final double offset = 0.11;
			MassComponent mass = new MassComponent();
			mass.setLength(massLength);
			mass.setComponentMass(massValue);
			mass.setAxialMethod(method);
			RocketComponent imported = roundTrip(mass, offset);

			// The body tube is the first component, so its front is the tip of the rocket
			final double expectedFromTip = switch (method) {
				case MIDDLE -> offset + (BODY_LENGTH - massLength) / 2;
				case BOTTOM -> offset + BODY_LENGTH - massLength;
				default -> offset;
			};
			assertEquals(expectedFromTip, imported.getComponentLocations()[0].getX(), EPSILON, method.toString());
		}
	}

	private RocketComponent roundTrip(RocketComponent component, double axialOffset) throws Exception {
		OpenRocketDocument document = OpenRocketDocumentFactory.createNewRocket();
		BodyTube body = new BodyTube();
		body.setLength(BODY_LENGTH);
		body.setOuterRadius(BODY_RADIUS);
		document.getRocket().getStage(0).addChild(body);
		body.addChild(component);
		component.setAxialOffset(axialOffset);

		String exported = new RockSimSaver().marshalToRockSim(document);

		OpenRocketDocument imported = OpenRocketDocumentFactory.createEmptyRocket();
		DocumentLoadingContext context = new DocumentLoadingContext();
		context.setOpenRocketDocument(imported);
		new RockSimLoader().loadFromStream(context,
				new ByteArrayInputStream(exported.getBytes(StandardCharsets.UTF_8)), null);
		return imported.getRocket().getChild(0).getChild(0).getChild(0);
	}
}
