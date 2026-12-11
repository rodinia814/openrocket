package info.openrocket.core.rocketcomponent;

import info.openrocket.core.l10n.Translator;
import info.openrocket.core.preset.ComponentPreset;
import info.openrocket.core.preset.ComponentPreset.Type;
import info.openrocket.core.startup.Application;
import info.openrocket.core.util.Coordinate;
import info.openrocket.core.util.CoordinateIF;
import info.openrocket.core.util.MathUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class CenteringRing extends RadiusRingComponent {

	public CenteringRing() {
		setOuterRadiusAutomatic(true);
		setInnerRadiusAutomatic(true);
		setLength(0.002);
		super.displayOrder_side = 7; // Order for displaying the component in the 2D side view
		super.displayOrder_back = 5; // Order for displaying the component in the 2D back view
	}

	private static final Translator trans = Application.getTranslator();

	/**
	 * A hole through the ring, at a position relative to the ring's axis.
	 *
	 * @param y      the y position of the hole centre
	 * @param z      the z position of the hole centre
	 * @param radius the hole radius
	 */
	public record Hole(double y, double z, double radius) {
	}

	@Override
	public double getInnerRadius() {
		// Implement sibling inner radius automation
		if (isInnerRadiusAutomatic()) {
			innerRadius = 0;
			for (InnerTube tube : getOverlappingInnerTubes()) {
				innerRadius = Math.max(innerRadius, tube.getOuterRadius());
			}
			if (this.getParent() != null) {
				innerRadius = Math.min(innerRadius, getOuterRadius());
			}
		}

		return super.getInnerRadius();
	}

	/**
	 * Return the inner tubes that the ring overlaps axially. These determine the automatic inner holes.
	 */
	private List<InnerTube> getOverlappingInnerTubes() {
		// Component can be parentless if detached from rocket
		if (this.getParent() == null) {
			return Collections.emptyList();
		}
		List<InnerTube> tubes = new ArrayList<>();
		for (RocketComponent sibling : this.getParent().getChildren()) {
			/*
			 * Only InnerTubes are considered when determining the automatic
			 * inner radius (for now).
			 */
			if (!(sibling instanceof InnerTube)) // Excludes itself
				continue;

			double pos1 = this.toRelative(Coordinate.NUL, sibling)[0].getX();
			double pos2 = this.toRelative(new Coordinate(getLength()), sibling)[0].getX();
			if (pos2 < 0 || pos1 > sibling.getLength())
				continue;

			tubes.add((InnerTube) sibling);
		}
		return tubes;
	}

	/**
	 * Return the holes of a ring with an automatic inner radius: one for every tube of every inner tube
	 * (including clusters and radially offset tubes) that the ring overlaps. A ring with a manual inner
	 * radius has a single centred hole of {@link #getInnerRadius()}, and this returns an empty list.
	 *
	 * @return the holes through the ring, relative to the ring's axis
	 */
	public List<Hole> getInnerHoles() {
		if (!isInnerRadiusAutomatic()) {
			return Collections.emptyList();
		}
		double outerRadius = getOuterRadius();
		List<Hole> holes = new ArrayList<>();
		for (InnerTube tube : getOverlappingInnerTubes()) {
			double radius = Math.min(tube.getOuterRadius(), outerRadius);
			for (CoordinateIF point : tube.getClusterPoints()) {
				holes.add(new Hole(point.getY() - getRadialShiftY(), point.getZ() - getRadialShiftZ(), radius));
			}
		}
		return holes;
	}

	/**
	 * Return the automatic holes if they are not a single hole on the ring's axis, which the plain ring
	 * model (outer and inner radius) already describes; otherwise null.
	 */
	private List<Hole> getOffAxisHoles() {
		List<Hole> holes = getInnerHoles();
		if (holes.isEmpty()) {
			return null;
		}
		if (holes.size() == 1 && MathUtil.equals(holes.get(0).y(), 0) && MathUtil.equals(holes.get(0).z(), 0)) {
			return null;
		}
		return holes;
	}

	/**
	 * Return whether the automatic holes differ from a single hole on the ring's axis, i.e. whether the ring
	 * holds a cluster or a radially offset inner tube.
	 */
	public boolean hasOffAxisHoles() {
		return getOffAxisHoles() != null;
	}

	/**
	 * Area properties of the ring face with off-axis holes: the net area, the position of its centroid,
	 * and its second moments about the ring's axis (polar) and about a transverse axis through the ring
	 * centre (averaged over the two transverse directions).
	 */
	private record Face(double area, double cy, double cz, double polar, double transverse) {
		static Face of(double outerRadius, List<Hole> holes) {
			double ro2 = MathUtil.pow2(outerRadius);
			double outerArea = Math.PI * ro2;
			double area = outerArea;
			double firstY = 0;
			double firstZ = 0;
			double polar = outerArea * ro2 / 2;
			double transverse = outerArea * ro2 / 4;
			for (Hole hole : holes) {
				double ri2 = MathUtil.pow2(hole.radius());
				double d2 = MathUtil.pow2(hole.y()) + MathUtil.pow2(hole.z());
				double holeArea = Math.PI * ri2;
				area -= holeArea;
				firstY -= holeArea * hole.y();
				firstZ -= holeArea * hole.z();
				polar -= holeArea * (ri2 / 2 + d2);
				transverse -= holeArea * (ri2 / 4 + d2 / 2);
			}
			if (area <= MathUtil.EPSILON) {
				return new Face(0, 0, 0, 0, 0);
			}
			return new Face(area, firstY / area, firstZ / area, polar, transverse);
		}

		double offset2() {
			return MathUtil.pow2(cy) + MathUtil.pow2(cz);
		}
	}

	@Override
	public double getComponentMass() {
		List<Hole> holes = getOffAxisHoles();
		if (holes == null) {
			return super.getComponentMass();
		}
		return Face.of(getOuterRadius(), holes).area() * getLength() * getMaterial().getDensity()
				* getInstanceCount();
	}

	@Override
	public CoordinateIF getComponentCG() {
		List<Hole> holes = getOffAxisHoles();
		if (holes == null) {
			return super.getComponentCG();
		}
		Face face = Face.of(getOuterRadius(), holes);
		double instanceMass = face.area() * getLength() * getMaterial().getDensity();
		if (getInstanceCount() == 1) {
			return new Coordinate(getLength() / 2, face.cy(), face.cz(), instanceMass);
		}
		CoordinateIF cg = Coordinate.ZERO;
		for (CoordinateIF c : getInstanceOffsets()) {
			cg = cg.average(c.setWeight(instanceMass));
		}
		return cg.add(getLength() / 2, face.cy(), face.cz());
	}

	@Override
	public double getRotationalUnitInertia() {
		List<Hole> holes = getOffAxisHoles();
		if (holes == null) {
			return super.getRotationalUnitInertia();
		}
		Face face = Face.of(getOuterRadius(), holes);
		if (face.area() <= 0) {
			return 0;
		}
		// About the axis through the CG, parallel to the ring axis
		return face.polar() / face.area() - face.offset2() + getInstanceSpreadRotationalUnitInertia();
	}

	@Override
	public double getLongitudinalUnitInertia() {
		List<Hole> holes = getOffAxisHoles();
		if (holes == null) {
			return super.getLongitudinalUnitInertia();
		}
		Face face = Face.of(getOuterRadius(), holes);
		if (face.area() <= 0) {
			return 0;
		}
		// About a transverse axis through the CG
		return face.transverse() / face.area() - face.offset2() / 2 + MathUtil.pow2(getLength()) / 12
				+ getInstanceSpreadLongitudinalUnitInertia();
	}

	@Override
	public void setOuterRadiusAutomatic(boolean auto) {
		super.setOuterRadiusAutomatic(auto);
	}

	@Override
	public void setInnerRadiusAutomatic(boolean auto) {
		super.setInnerRadiusAutomatic(auto);
	}

	@Override
	public String getComponentName() {
		return trans.get("CenteringRing.CenteringRing");
	}

	@Override
	public boolean allowsChildren() {
		return false;
	}

	@Override
	public boolean isCompatible(Class<? extends RocketComponent> type) {
		return false;
	}

	@Override
	public Type getPresetType() {
		return ComponentPreset.Type.CENTERING_RING;
	}

}
