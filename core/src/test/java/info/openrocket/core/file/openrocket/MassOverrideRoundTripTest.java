package info.openrocket.core.file.openrocket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.Module;
import com.google.inject.util.Modules;

import info.openrocket.core.ServicesForTesting;
import info.openrocket.core.database.ComponentPresetDao;
import info.openrocket.core.database.ComponentPresetDatabase;
import info.openrocket.core.document.OpenRocketDocument;
import info.openrocket.core.document.OpenRocketDocumentFactory;
import info.openrocket.core.file.GeneralRocketLoader;
import info.openrocket.core.logging.ErrorSet;
import info.openrocket.core.logging.Warning;
import info.openrocket.core.logging.WarningSet;
import info.openrocket.core.material.Material;
import info.openrocket.core.motor.Manufacturer;
import info.openrocket.core.plugin.PluginModule;
import info.openrocket.core.preset.ComponentPreset;
import info.openrocket.core.preset.ComponentPresetFactory;
import info.openrocket.core.preset.TypedPropertyMap;
import info.openrocket.core.rocketcomponent.AxialStage;
import info.openrocket.core.rocketcomponent.BodyTube;
import info.openrocket.core.rocketcomponent.MassComponent;
import info.openrocket.core.rocketcomponent.Parachute;
import info.openrocket.core.rocketcomponent.RailButton;
import info.openrocket.core.rocketcomponent.Rocket;
import info.openrocket.core.startup.Application;

/**
 * Save/load round trips of mass overrides, and of components linked to a preset.
 */
public class MassOverrideRoundTripTest {

	private static final String MANUFACTURER = "RoundTripChutes";
	private static final String PART_NO = "RT-24";
	private static final double PRESET_MASS = 0.050;

	private static final double RAIL_BUTTON_CD = 1.1;

	private static final double TUBE_LENGTH = 0.3;
	private static final double TUBE_RADIUS = 0.02;
	private static final double TUBE_THICKNESS = 0.001;
	private static final double COMPONENT_LENGTH = 0.05;
	private static final double COMPONENT_RADIUS = 0.01;
	private static final double COMPONENT_MASS = 0.100;
	private static final double OVERRIDE_MASS = 0.500;
	private static final double DELTA = 1e-9;

	/** A parachute linked to a preset, saved with automatic CD and a diameter of 0.3 m; the preset attributes follow. */
	private static final String CHUTE_XML = """
			<?xml version="1.0" encoding="utf-8"?>
			<openrocket version="1.10" creator="test">
			  <rocket>
			    <name>Rocket</name>
			    <subcomponents>
			      <stage>
			        <name>Sustainer</name>
			        <subcomponents>
			          <bodytube>
			            <name>Body tube</name>
			            <length>0.3</length>
			            <thickness>0.001</thickness>
			            <radius>0.02</radius>
			            <subcomponents>
			              <parachute>
			                <name>Chute</name>
			                <preset type="PARACHUTE" manufacturer="%s" partno="%s"%s/>
			                <cd>auto</cd>
			                <diameter>0.3</diameter>
			              </parachute>
			            </subcomponents>
			          </bodytube>
			        </subcomponents>
			      </stage>
			    </subcomponents>
			  </rocket>
			</openrocket>
			""";

	private static ComponentPreset parachutePreset;
	private static ComponentPreset railButtonPreset;

	@BeforeAll
	public static void setup() throws Exception {
		TypedPropertyMap spec = new TypedPropertyMap();
		spec.put(ComponentPreset.TYPE, ComponentPreset.Type.PARACHUTE);
		spec.put(ComponentPreset.MANUFACTURER, Manufacturer.getManufacturer(MANUFACTURER));
		spec.put(ComponentPreset.PARTNO, PART_NO);
		spec.put(ComponentPreset.DIAMETER, 0.6);
		spec.put(ComponentPreset.LINE_COUNT, 8);
		spec.put(ComponentPreset.LINE_LENGTH, 0.5);
		spec.put(ComponentPreset.MATERIAL, Material.newMaterial(Material.Type.SURFACE, "rtSurface", 0.05, true));
		spec.put(ComponentPreset.LINE_MATERIAL, Material.newMaterial(Material.Type.LINE, "rtLine", 0.002, true));
		spec.put(ComponentPreset.MASS, PRESET_MASS);
		parachutePreset = ComponentPresetFactory.create(spec);

		TypedPropertyMap railButton = new TypedPropertyMap();
		railButton.put(ComponentPreset.TYPE, ComponentPreset.Type.RAIL_BUTTON);
		railButton.put(ComponentPreset.MANUFACTURER, Manufacturer.getManufacturer(MANUFACTURER));
		railButton.put(ComponentPreset.PARTNO, "RT-RB");
		railButton.put(ComponentPreset.OUTER_DIAMETER, 0.01);
		railButton.put(ComponentPreset.INNER_DIAMETER, 0.005);
		railButton.put(ComponentPreset.HEIGHT, 0.01);
		railButton.put(ComponentPreset.BASE_HEIGHT, 0.003);
		railButton.put(ComponentPreset.FLANGE_HEIGHT, 0.003);
		railButton.put(ComponentPreset.CD, RAIL_BUTTON_CD);
		railButton.put(ComponentPreset.MATERIAL, Material.newMaterial(Material.Type.BULK, "rtBulk", 1000, true));
		railButtonPreset = ComponentPresetFactory.create(railButton);

		ComponentPresetDatabase presets = new ComponentPresetDatabase();
		presets.insert(parachutePreset);
		presets.insert(railButtonPreset);

		Module dbOverrides = new AbstractModule() {
			@Override
			protected void configure() {
				bind(ComponentPresetDao.class).toInstance(presets);
			}
		};
		Injector injector = Guice.createInjector(
				Modules.override(new ServicesForTesting()).with(dbOverrides), new PluginModule());
		Application.setInjector(injector);
	}

	/**
	 * Regression test for #3398: saving a mass component whose mass is overridden must not replace the
	 * component's own mass with the override mass.
	 */
	@Test
	public void testMassComponentOverrideKeepsComponentMass() throws Exception {
		Rocket rocket = createRocket();
		MassComponent mass = new MassComponent(COMPONENT_LENGTH, COMPONENT_RADIUS, COMPONENT_MASS);
		mass.setOverrideMass(OVERRIDE_MASS);
		mass.setMassOverridden(true);
		bodyTube(rocket).addChild(mass);

		MassComponent loaded = assertInstanceOf(MassComponent.class, bodyTube(roundTrip(rocket)).getChild(0));

		assertTrue(loaded.isMassOverridden());
		assertEquals(OVERRIDE_MASS, loaded.getOverrideMass(), DELTA);
		assertEquals(COMPONENT_MASS, loaded.getComponentMass(), DELTA);

		loaded.setMassOverridden(false);
		assertEquals(COMPONENT_MASS, loaded.getMass(), DELTA);
	}

	/**
	 * A parachute preset turns on the mass override. When the user turns it off again, it must stay off
	 * after saving and reopening the design.
	 */
	@Test
	public void testParachutePresetWithOverrideDisabledStaysDisabled() throws Exception {
		Rocket rocket = createRocket();
		Parachute chute = new Parachute();
		bodyTube(rocket).addChild(chute);
		chute.loadPreset(parachutePreset);
		assertTrue(chute.isMassOverridden(), "test premise: the preset turns on the mass override");
		chute.setMassOverridden(false);
		double componentMass = chute.getComponentMass();

		Parachute loaded = assertInstanceOf(Parachute.class, bodyTube(roundTrip(rocket)).getChild(0));

		assertSame(parachutePreset, loaded.getPresetComponent());
		assertFalse(loaded.isMassOverridden());
		assertEquals(componentMass, loaded.getMass(), 1e-9);
	}

	/**
	 * A user-entered override mass on a parachute linked to a preset must survive the round trip.
	 */
	@Test
	public void testParachutePresetWithCustomOverrideKeepsOverride() throws Exception {
		Rocket rocket = createRocket();
		Parachute chute = new Parachute();
		bodyTube(rocket).addChild(chute);
		chute.loadPreset(parachutePreset);
		chute.setOverrideMass(0.075);

		Parachute loaded = assertInstanceOf(Parachute.class, bodyTube(roundTrip(rocket)).getChild(0));

		assertTrue(loaded.isMassOverridden());
		assertEquals(0.075, loaded.getMass(), 1e-9);
	}

	/**
	 * A rail button preset with a CD turns on the CD override. When the user turns it off again, it must stay off
	 * after saving and reopening the design.
	 */
	@Test
	public void testRailButtonPresetWithCdOverrideDisabledStaysDisabled() throws Exception {
		Rocket rocket = createRocket();
		RailButton button = new RailButton();
		bodyTube(rocket).addChild(button);
		button.loadPreset(railButtonPreset);
		assertTrue(button.isCDOverridden(), "test premise: the preset turns on the CD override");
		button.setCDOverridden(false);

		RailButton loaded = assertInstanceOf(RailButton.class, bodyTube(roundTrip(rocket)).getChild(0));

		assertSame(railButtonPreset, loaded.getPresetComponent());
		assertFalse(loaded.isCDOverridden());
	}

	/**
	 * When the saved digest no longer matches the database (for example after a preset database update), the part
	 * keeps the values saved with it and is no longer linked to the preset, with a warning saying so. Loading the
	 * changed preset would change the part: here the parachute's automatic CD would become the preset's CD.
	 */
	@Test
	public void testChangedPresetKeepsSavedValues() throws Exception {
		String xml = CHUTE_XML.formatted(MANUFACTURER, PART_NO, " digest=\"outdated-digest\"");

		Parachute loaded = loadChute(xml, "has changed since the design was saved");
		assertNull(loaded.getPresetComponent());
		assertEquals(0.3, loaded.getDiameter(), 1e-9);
		assertTrue(loaded.isCDAutomatic());
		assertEquals(Parachute.DEFAULT_CD, loaded.getCD(), 1e-9);
	}

	/**
	 * Without a saved digest, the part keeps its saved values and is not linked, with a warning that the digest is
	 * missing.
	 */
	@Test
	public void testPresetWithoutDigestKeepsSavedValues() throws Exception {
		String xml = CHUTE_XML.formatted(MANUFACTURER, PART_NO, "");
		Parachute loaded = loadChute(xml, "no digest specified");
		assertNull(loaded.getPresetComponent());
		assertEquals(0.3, loaded.getDiameter(), 1e-9);
	}

	private static Parachute loadChute(String xml, String expectedWarning) throws Exception {
		GeneralRocketLoader loader = new GeneralRocketLoader((java.io.File) null);
		OpenRocketDocument document = loader.load(
				new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)), "chute.ork");
		List<String> messages = new ArrayList<>();
		for (Warning w : loader.getWarnings()) {
			messages.add(w.toString());
		}
		assertTrue(messages.size() == 1 && messages.get(0).contains(expectedWarning),
				"expected one warning containing \"" + expectedWarning + "\", got " + messages);
		return assertInstanceOf(Parachute.class, bodyTube(document.getRocket()).getChild(0));
	}

	private static Rocket createRocket() {
		Rocket rocket = new Rocket();
		AxialStage stage = new AxialStage();
		rocket.addChild(stage);
		stage.addChild(new BodyTube(TUBE_LENGTH, TUBE_RADIUS, TUBE_THICKNESS));
		return rocket;
	}

	private static BodyTube bodyTube(Rocket rocket) {
		return assertInstanceOf(BodyTube.class, rocket.getStage(0).getChild(0));
	}

	private static Rocket roundTrip(Rocket rocket) throws Exception {
		OpenRocketDocument document = OpenRocketDocumentFactory.createDocumentFromRocket(rocket);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		new OpenRocketSaver().save(out, document, document.getDefaultStorageOptions(), new WarningSet(),
				new ErrorSet());

		GeneralRocketLoader loader = new GeneralRocketLoader((java.io.File) null);
		OpenRocketDocument loaded = loader.load(new ByteArrayInputStream(out.toByteArray()), "round-trip.ork");
		assertNotNull(loaded);
		return loaded.getRocket();
	}
}
