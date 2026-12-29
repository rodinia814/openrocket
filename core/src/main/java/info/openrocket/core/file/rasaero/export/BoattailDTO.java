package info.openrocket.core.file.rasaero.export;

import info.openrocket.core.file.rasaero.RASAeroCommonConstants;
import info.openrocket.core.logging.ErrorSet;
import info.openrocket.core.logging.WarningSet;
import info.openrocket.core.l10n.Translator;
import info.openrocket.core.rocketcomponent.FinSet;
import info.openrocket.core.rocketcomponent.RocketComponent;
import info.openrocket.core.startup.Application;
import info.openrocket.core.rocketcomponent.Transition;
import info.openrocket.core.file.rasaero.export.RASAeroSaver.RASAeroExportException;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElementRef;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlTransient;

@XmlRootElement(name = RASAeroCommonConstants.BOATTAIL)
@XmlAccessorType(XmlAccessType.FIELD)
public class BoattailDTO extends TransitionDTO {
    @XmlElementRef(name = RASAeroCommonConstants.FIN, type = FinDTO.class)
    private FinDTO fin;

    @XmlTransient
    private static final Translator trans = Application.getTranslator();

    /**
     * We need a default no-args constructor.
     */
    public BoattailDTO() {
        super();
    }

    public BoattailDTO(Transition boattail, WarningSet warnings, ErrorSet errors) throws RASAeroExportException {
        super(boattail, warnings, errors);

        setPartType(RASAeroCommonConstants.BOATTAIL);
        // RASAero writes the front diameter of a boat tail here, and the rear diameter of a transition
        setDiameter(boattail.getForeRadius() * 2 * RASAeroCommonConstants.OPENROCKET_TO_RASAERO_LENGTH);

        for (RocketComponent child : boattail.getChildren()) {
            if (!(child instanceof FinSet)) {
                continue;
            }
            if (fin != null) {
                // RASAero has one fin set per boat tail
                warnings.add(String.format(trans.get("RASAeroExport.warningB4"), boattail.getName(), child.getName()));
                continue;
            }
            fin = new FinDTO((FinSet) child, warnings, errors);
        }
    }

    public FinDTO getFin() {
        return fin;
    }

    /**
     * Returns whether a component is a boattail as created by the RASAero importer: a single, centered pod set that
     * only contains the boattail transition.
     *
     * @param component the component to check
     * @return true if the component is a boattail pod
     */
    public static boolean isBoattailPod(RocketComponent component) {
        return FinCanDTO.isInlinePod(component) && component.getChildCount() == 1
                && component.getChild(0) instanceof Transition;
    }
}
