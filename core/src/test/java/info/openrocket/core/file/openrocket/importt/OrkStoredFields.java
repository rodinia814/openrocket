package info.openrocket.core.file.openrocket.importt;

import java.io.File;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import info.openrocket.core.document.OpenRocketDocument;
import info.openrocket.core.file.GeneralRocketLoader;
import info.openrocket.core.material.Material;
import info.openrocket.core.rocketcomponent.AxialStage;
import info.openrocket.core.rocketcomponent.BodyTube;
import info.openrocket.core.rocketcomponent.Bulkhead;
import info.openrocket.core.rocketcomponent.DesignType;
import info.openrocket.core.rocketcomponent.ReferenceType;
import info.openrocket.core.rocketcomponent.Rocket;
import info.openrocket.core.rocketcomponent.RocketComponent;
import info.openrocket.core.rocketcomponent.Transition;
import info.openrocket.core.util.CoordinateIF;
import info.openrocket.core.util.LineStyle;
import info.openrocket.core.util.ORColor;

/**
 * The stored fields of a design's components, for checking that a {@code .ork} reader keeps every field: the
 * values of every public getter that has a matching public setter (so a stored, settable property, not a derived
 * one), for every component, keyed by component id.
 */
public final class OrkStoredFields {

	private OrkStoredFields() {
	}

	/**
	 * The stored fields of every component of the rocket, the rocket included, in tree order.
	 *
	 * @return component id to {"class", "name", and property name to value}
	 */
	public static Map<String, Map<String, Object>> dump(Rocket rocket) {
		Map<String, Map<String, Object>> result = new LinkedHashMap<>();
		for (Iterator<RocketComponent> it = rocket.iterator(true); it.hasNext();) {
			RocketComponent c = it.next();
			Map<String, Object> fields = new TreeMap<>();
			for (Method getter : properties(c.getClass())) {
				Object value;
				try {
					value = simple(getter.invoke(c));
				} catch (Exception e) {
					continue;
				}
				if (value != null) {
					fields.put(propertyName(getter), value);
				}
			}
			Map<String, Object> entry = new LinkedHashMap<>();
			entry.put("class", c.getClass().getSimpleName());
			entry.put("name", c.getName());
			entry.put("fields", fields);
			result.put(c.getID().toString(), entry);
		}
		return result;
	}

	/** Public no-argument getters with a public setter of the same property and type. */
	private static List<Method> properties(Class<?> cls) {
		List<Method> result = new ArrayList<>();
		for (Method m : cls.getMethods()) {
			if (m.getParameterCount() != 0 || Modifier.isStatic(m.getModifiers())) {
				continue;
			}
			String name = m.getName();
			String property;
			if (name.startsWith("get") && name.length() > 3) {
				property = name.substring(3);
			} else if (name.startsWith("is") && name.length() > 2) {
				property = name.substring(2);
			} else {
				continue;
			}
			try {
				cls.getMethod("set" + property, m.getReturnType());
			} catch (NoSuchMethodException e) {
				continue;
			}
			if (simpleType(m.getReturnType())) {
				result.add(m);
			}
		}
		result.sort(Comparator.comparing(Method::getName));
		return result;
	}

	private static boolean simpleType(Class<?> t) {
		return t.isPrimitive() || t == String.class || t.isEnum() || Number.class.isAssignableFrom(t)
				|| t == Boolean.class || Material.class.isAssignableFrom(t) || t == ORColor.class
				|| CoordinateIF.class.isAssignableFrom(t);
	}

	private static String propertyName(Method getter) {
		String n = getter.getName();
		return n.startsWith("is") ? n.substring(2) : n.substring(3);
	}

	/** A comparable, JSON-friendly form of a property value. */
	private static Object simple(Object v) {
		if (v instanceof Enum) {
			return ((Enum<?>) v).name();
		}
		if (v instanceof Material) {
			Material m = (Material) v;
			return m.getType().name() + ":" + m.getName() + ":" + m.getDensity();
		}
		if (v instanceof ORColor) {
			ORColor c = (ORColor) v;
			return Arrays.asList(c.getRed(), c.getGreen(), c.getBlue(), c.getAlpha());
		}
		if (v instanceof CoordinateIF) {
			CoordinateIF c = (CoordinateIF) v;
			return Arrays.asList(c.getX(), c.getY(), c.getZ(), c.getWeight());
		}
		return v;
	}

	/**
	 * A design that sets the reader fields the bundled examples leave out: the rocket's design information and
	 * custom reference length, a line style, CD and CG overrides with their subcomponent flags, a transition with
	 * a fixed fore radius and a capped fore shoulder, and a bulkhead.
	 */
	public static OpenRocketDocument supplementaryDesign(File base) throws Exception {
		OpenRocketDocument doc = new GeneralRocketLoader(base).load();
		Rocket rocket = doc.getRocket();
		rocket.setName("Field coverage fixture");
		rocket.setDesigner("Fixture designer");
		rocket.setRevision("Revision 7");
		rocket.setDesignType(DesignType.MODIFIED_KIT);
		rocket.setKitName("Fixture kit");
		rocket.setReferenceType(ReferenceType.CUSTOM);
		rocket.setCustomReferenceLength(0.0321);

		AxialStage stage = (AxialStage) rocket.getChild(0);
		BodyTube body = null;
		for (RocketComponent c : stage.getChildren()) {
			if (c instanceof BodyTube) {
				body = (BodyTube) c;
			}
		}
		body.setLineStyle(LineStyle.DASHED);
		body.setOverrideCD(0.123);
		body.setCDOverridden(true);
		body.setSubcomponentsOverriddenCD(true);
		body.setOverrideCGX(0.0456);
		body.setCGOverridden(true);
		body.setSubcomponentsOverriddenCG(true);

		// Fixed IDs keep the saved fixture the same from run to run.
		Transition transition = new Transition();
		transition.setID(UUID.nameUUIDFromBytes("Fixture transition".getBytes(StandardCharsets.UTF_8)));
		transition.setName("Fixture transition");
		transition.setLength(0.05);
		transition.setForeRadiusAutomatic(false);
		transition.setForeRadius(body.getOuterRadius());
		transition.setAftRadiusAutomatic(false);
		transition.setAftRadius(body.getOuterRadius() * 0.6);
		transition.setForeShoulderRadius(body.getInnerRadius());
		transition.setForeShoulderLength(0.02);
		transition.setForeShoulderThickness(0.001);
		transition.setForeShoulderCapped(true);
		stage.addChild(transition);

		Bulkhead bulkhead = new Bulkhead();
		bulkhead.setID(UUID.nameUUIDFromBytes("Fixture bulkhead".getBytes(StandardCharsets.UTF_8)));
		bulkhead.setName("Fixture bulkhead");
		bulkhead.setLength(0.003);
		body.addChild(bulkhead);
		return doc;
	}
}
