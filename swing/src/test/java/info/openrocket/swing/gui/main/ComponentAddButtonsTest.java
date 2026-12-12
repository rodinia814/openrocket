package info.openrocket.swing.gui.main;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.lang.reflect.Field;

import javax.swing.JViewport;
import javax.swing.tree.DefaultTreeSelectionModel;

import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Module;
import com.google.inject.util.Modules;

import info.openrocket.core.database.ComponentPresetDao;
import info.openrocket.core.database.ComponentPresetDatabase;
import info.openrocket.core.database.motor.MotorDatabase;
import info.openrocket.core.database.motor.ThrustCurveMotorSetDatabase;
import info.openrocket.core.document.OpenRocketDocument;
import info.openrocket.core.document.OpenRocketDocumentFactory;
import info.openrocket.core.plugin.PluginModule;
import info.openrocket.core.preferences.ApplicationPreferences;
import info.openrocket.core.rocketcomponent.AxialStage;
import info.openrocket.core.rocketcomponent.BodyTube;
import info.openrocket.core.rocketcomponent.NoseCone;
import info.openrocket.core.rocketcomponent.ParallelStage;
import info.openrocket.core.rocketcomponent.Rocket;
import info.openrocket.core.rocketcomponent.RocketComponent;
import info.openrocket.core.startup.Application;
import info.openrocket.core.util.Pair;
import info.openrocket.swing.ServicesForTesting;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ComponentAddButtonsTest {

	@BeforeAll
	static void setUpApplication() {
		Module overrides = new AbstractModule() {
			@Override
			protected void configure() {
				bind(MotorDatabase.class).toInstance(new ThrustCurveMotorSetDatabase());
				bind(ComponentPresetDao.class).toInstance(new ComponentPresetDatabase());
			}
		};
		Application.setInjector(Guice.createInjector(Modules.override(new ServicesForTesting()).with(overrides),
				new PluginModule()));
	}

	@AfterEach
	void resetPreference() {
		Application.getPreferences().putInt(ApplicationPreferences.STAGE_INSERT_POSITION_KEY, 0);
	}

	private static ComponentButton stageButton(OpenRocketDocument document) throws Exception {
		ComponentAddButtons buttons = new ComponentAddButtons(document, new DefaultTreeSelectionModel(),
				new JViewport());
		Field field = ComponentAddButtons.class.getDeclaredField("buttons");
		field.setAccessible(true);
		return ((ComponentButton[][]) field.get(buttons))[0][0];
	}

	@Test
	void insertingAStageFromABoosterSetPutsItAfterTheBoostersStage() throws Exception {
		// The Stage button took the nearest stage, which for a booster set is not among the rocket's children, so
		// "Insert here" put the new stage first
		Rocket rocket = new Rocket();
		AxialStage sustainer = new AxialStage();
		AxialStage booster = new AxialStage();
		rocket.addChild(sustainer);
		rocket.addChild(booster);
		sustainer.addChild(new NoseCone());
		BodyTube tube = new BodyTube();
		sustainer.addChild(tube);
		ParallelStage boosters = new ParallelStage();
		tube.addChild(boosters);
		BodyTube boosterTube = new BodyTube();
		boosters.addChild(boosterTube);
		booster.addChild(new BodyTube());
		OpenRocketDocument document = OpenRocketDocumentFactory.createDocumentFromRocket(rocket);
		Application.getPreferences().putInt(ApplicationPreferences.STAGE_INSERT_POSITION_KEY, 1);

		ComponentButton button = stageButton(document);
		for (RocketComponent selected : new RocketComponent[] { boosters, boosterTube, tube, sustainer }) {
			Pair<RocketComponent, Integer> position = button.getAdditionPosition(selected);
			assertSame(rocket, position.getU(), selected.getName());
			assertEquals(1, position.getV(), selected.getName());
		}
		assertEquals(2, button.getAdditionPosition(booster).getV());
	}
}
