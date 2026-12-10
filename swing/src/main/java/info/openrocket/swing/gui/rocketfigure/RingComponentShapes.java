package info.openrocket.swing.gui.rocketfigure;


import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.util.List;

import info.openrocket.core.rocketcomponent.CenteringRing;
import info.openrocket.core.rocketcomponent.RingComponent;
import info.openrocket.core.rocketcomponent.RocketComponent;
import info.openrocket.core.util.Coordinate;
import info.openrocket.core.util.CoordinateIF;
import info.openrocket.core.util.Transformation;


public class RingComponentShapes extends RocketComponentShapes {
	@Override
	public Class<? extends RocketComponent> getShapeClass() {
		return RingComponent.class;
	}

	@Override
	public RocketComponentShapes[] getShapesSide(final RocketComponent component, final Transformation transformation) {


		RingComponent tube = (RingComponent) component;
		Shape[] s;
		
		double length = tube.getLength();
		double outerRadius = tube.getOuterRadius();
		double innerRadius = tube.getInnerRadius();
		
		if ((tube instanceof CenteringRing ring) && ring.hasOffAxisHoles()) {
			// The holes are off the axis, so there is no single inner tube outline to draw
			s = new Shape[] {
			        TubeShapes.getShapesSide(transformation, length, outerRadius)
		    };
		} else if ((outerRadius-innerRadius >= 0.0012) && (innerRadius > 0)) {
			// Draw outer and inner
			s = new Shape[] {
			        TubeShapes.getShapesSide(transformation, length, outerRadius),
			        TubeShapes.getShapesSide(transformation, length, innerRadius)
			};			        
		} else {
			// Draw only outer
			s = new Shape[] {
			        TubeShapes.getShapesSide(transformation, length, outerRadius)
		    };                  
		}
		return RocketComponentShapes.toArray( s, component);
	}


	@Override
	public RocketComponentShapes[] getShapesBack(final RocketComponent component, final Transformation transformation) {
		RingComponent tube = (RingComponent) component;
		Shape[] s;
		
		double outerRadius = tube.getOuterRadius();
        double innerRadius = tube.getInnerRadius();
        
        if ((tube instanceof CenteringRing ring) && ring.hasOffAxisHoles()) {
            // Draw the outer edge and every hole, e.g. one for each tube of a cluster
            List<CenteringRing.Hole> holes = ring.getInnerHoles();
            s = new Shape[holes.size() + 1];
            s[0] = TubeShapes.getShapesBack(transformation, outerRadius);
            for (int i = 0; i < holes.size(); i++) {
                CenteringRing.Hole hole = holes.get(i);
                CoordinateIF center = transformation.transform(new Coordinate(0, hole.y(), hole.z()));
                s[i + 1] = new Ellipse2D.Double(center.getZ() - hole.radius(), center.getY() - hole.radius(),
                        2 * hole.radius(), 2 * hole.radius());
            }
        } else if ((outerRadius-innerRadius >= 0.0012) && (innerRadius > 0)) {
            s = new Shape[] {
                    TubeShapes.getShapesBack(transformation, outerRadius),
                    TubeShapes.getShapesBack(transformation, innerRadius)
            };
        }else {
            s = new Shape[] {
                    TubeShapes.getShapesBack(transformation, outerRadius)
            };
        }
		
		return RocketComponentShapes.toArray( s, component);
	}
	
}
