package info.openrocket.core.file.openrocket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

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
import info.openrocket.core.rocketcomponent.Rocket;
import info.openrocket.core.startup.Application;

/**
 * Save/load round trips of mass overrides, and of components linked to a preset.
 */
public class MassOverrideRoundTripTest {

	private static final String MANUFACTURER = "RoundTripChutes";
	private static final String PART_NO = "RT-24";
	private static final double PRESET_MASS = 0.050;

	private static ComponentPreset parachutePreset;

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

		ComponentPresetDatabase presets = new ComponentPresetDatabase();
		presets.insert(parachutePreset);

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
		MassComponent mass = new MassComponent(0.05, 0.01, 0.100);
		mass.setOverrideMass(0.500);
		mass.setMassOverridden(true);
		bodyTube(rocket).addChild(mass);

		MassComponent loaded = assertInstanceOf(MassComponent.class, bodyTube(roundTrip(rocket)).getChild(0));

		assertTrue(loaded.isMassOverridden());
		assertEquals(0.500, loaded.getOverrideMass(), 1e-9);
		assertEquals(0.100, loaded.getComponentMass(), 1e-9);

		loaded.setMassOverridden(false);
		assertEquals(0.100, loaded.getMass(), 1e-9);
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
	 * When the saved digest no longer matches the database (for example after a preset database update),
	 * the preset of the saved type with the same manufacturer and part number is used, with a warning.
	 */
	@Test
	public void testPresetMatchedByTypeWhenDigestChanged() throws Exception {
		String xml = """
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
				                <preset type="PARACHUTE" manufacturer="%s" partno="%s" digest="outdated-digest"/>
				              </parachute>
				            </subcomponents>
				          </bodytube>
				        </subcomponents>
				      </stage>
				    </subcomponents>
				  </rocket>
				</openrocket>
				""".formatted(MANUFACTURER, PART_NO);

		GeneralRocketLoader loader = new GeneralRocketLoader((java.io.File) null);
		OpenRocketDocument document = loader.load(
				new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)), "outdated-digest.ork");

		Parachute loaded = assertInstanceOf(Parachute.class, bodyTube(document.getRocket()).getChild(0));
		assertSame(parachutePreset, loaded.getPresetComponent());
		assertEquals(0.6, loaded.getDiameter(), 1e-9);

		boolean wrongDigestWarning = false;
		for (Warning w : loader.getWarnings()) {
			wrongDigestWarning |= w.toString().contains("has wrong digest");
		}
		assertTrue(wrongDigestWarning, "expected a wrong-digest warning, got " + loader.getWarnings());
	}

	private static Rocket createRocket() {
		Rocket rocket = new Rocket();
		AxialStage stage = new AxialStage();
		rocket.addChild(stage);
		stage.addChild(new BodyTube(0.3, 0.02, 0.001));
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
