package info.openrocket.core.file.openrocket.importt;

import java.util.HashMap;
import java.util.List;

import info.openrocket.core.logging.Warning;
import info.openrocket.core.logging.WarningSet;
import info.openrocket.core.preset.ComponentPreset;
import info.openrocket.core.rocketcomponent.RocketComponent;
import info.openrocket.core.startup.Application;
import info.openrocket.core.util.Reflection;

////ComponentPresetSetter  -  sets a ComponentPreset value
class ComponentPresetSetter implements Setter {
	private final Reflection.Method setMethod;
	private Object[] extraParameters = null;

	public ComponentPresetSetter(Reflection.Method set) {
		this.setMethod = set;
	}

	public ComponentPresetSetter(Reflection.Method set, Object... parameters) {
		this.setMethod = set;
		this.extraParameters = parameters;
	}

	@Override
	public void set(RocketComponent c, String name, HashMap<String, String> attributes,
			WarningSet warnings) {
		String manufacturerName = attributes.get("manufacturer");
		if (manufacturerName == null) {
			warnings.add(Warning.fromString("Invalid ComponentPreset for component " + c.getName() + ", no manufacturer specified.  Ignored"));
			return;
		}
		
		String productNo = attributes.get("partno");
		if (productNo == null) {
			warnings.add(Warning.fromString("Invalid ComponentPreset for component " + c.getName() + ", no partno specified.  Ignored"));
			return;
		}
		
		String digest = attributes.get("digest");
		if (digest == null) {
			warnings.add(Warning.fromString("Invalid ComponentPreset for component " + c.getName() + ", no digest specified."));
		}
		
		String type = attributes.get("type");
		if (type == null) {
			warnings.add(Warning.fromString("Invalid ComponentPreset for component " + c.getName() + ", no type specified."));
		}
		
		List<ComponentPreset> presets = Application.getComponentPresetDao().find(manufacturerName, productNo);
		ComponentPreset matchingPreset = null;
		for (ComponentPreset preset : presets) {
			if (digest != null && preset.getDigest().equals(digest)) {
				matchingPreset = preset;
				break;
			}
		}

		// Only a preset with the saved digest is linked. A part whose preset has changed since the design was saved
		// (for example after a preset database update) keeps the values saved with it: loading the changed preset
		// would change the part, because not everything a preset sets is saved in the file (automatic parachute CD,
		// rail button heights clamped while they are read back, overrides that are off). Without a saved digest, the
		// part is not linked either; the missing digest has been warned about above.
		if (matchingPreset == null) {
			if (presets.isEmpty()) {
				warnings.add(Warning.fromString("No matching ComponentPreset for component " + c.getName() + " found matching " + manufacturerName + " " + productNo));
			} else if (digest != null) {
				warnings.add(Warning.fromString("The component database entry for " + manufacturerName + " " + productNo
						+ " has changed since the design was saved; component " + c.getName()
						+ " keeps its saved values and is no longer linked to it"));
			}
			return;
		}

		// The preset loader can override the component name, so first store it and then apply it again
		String componentName = c.getName();
		// Some presets turn on the mass override (parachutes, rail buttons) or the CD override (rail buttons). The
		// file saves the overrides separately, after the preset, and only when they are on, so the preset must not
		// change them here: otherwise an override the user had turned off comes back on.
		boolean massOverridden = c.isMassOverridden();
		boolean cdOverridden = c.isCDOverridden();
		if (extraParameters != null) {
			setMethod.invoke(c, matchingPreset, extraParameters);
		} else {
			setMethod.invoke(c, matchingPreset);
		}
		c.setName(componentName);
		c.setMassOverridden(massOverridden);
		c.setCDOverridden(cdOverridden);
	}
}
