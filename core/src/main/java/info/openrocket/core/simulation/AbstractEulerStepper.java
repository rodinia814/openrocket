package info.openrocket.core.simulation;

import info.openrocket.core.logging.SimulationAbort;
import info.openrocket.core.util.Coordinate;
import info.openrocket.core.util.CoordinateIF;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import info.openrocket.core.aerodynamics.AerodynamicForces;
import info.openrocket.core.aerodynamics.FlightConditions;
import info.openrocket.core.l10n.Translator;
import info.openrocket.core.masscalc.RigidBody;
import info.openrocket.core.models.atmosphere.AtmosphericConditions;
import info.openrocket.core.rocketcomponent.DeploymentConfiguration;
import info.openrocket.core.rocketcomponent.RecoveryDevice;
import info.openrocket.core.rocketcomponent.RocketComponent;
import info.openrocket.core.simulation.exception.SimulationException;
import info.openrocket.core.simulation.listeners.SimulationListenerHelper;
import info.openrocket.core.startup.Application;
import info.openrocket.core.util.MathUtil;
import info.openrocket.core.util.WorldCoordinate;
import info.openrocket.core.util.MutableCoordinate;

public abstract class AbstractEulerStepper extends AbstractSimulationStepper {
	private static final Logger log = LoggerFactory.getLogger(AbstractEulerStepper.class);
	private static final Translator trans = Application.getTranslator();

	private static final double RECOVERY_TIME_STEP = 0.5;

	DataStore store = new DataStore();
	private final MutableCoordinate airSpeedScratch = new MutableCoordinate();
	private final MutableCoordinate accelerationScratch = new MutableCoordinate();
	
	@Override
	public SimulationStatus initialize(SimulationStatus status) {

		return status;
	}

	protected abstract double computeCD(SimulationStatus status);
	
	/**
	 * The highest deployment altitude below z of a recovery device that deploys at an altitude and has not
	 * deployed yet.
	 *
	 * @return the altitude, or NaN if there is none
	 */
	private static double nextDeploymentAltitudeBelow(SimulationStatus status, double z) {
		double next = Double.NaN;
		for (RocketComponent c : status.getConfiguration().getActiveComponents()) {
			if (!(c instanceof RecoveryDevice) || status.getDeployedRecoveryDevices().contains(c)) {
				continue;
			}
			DeploymentConfiguration deploy = ((RecoveryDevice) c).getDeploymentConfigurations()
					.get(status.getConfiguration().getFlightConfigurationID());
			if (deploy.getDeployEvent() != DeploymentConfiguration.DeployEvent.ALTITUDE) {
				continue;
			}
			final double h = deploy.getDeployAltitude();
			if (h < z && !(h <= next)) {
				next = h;
			}
		}
		return next;
	}

	/**
	 * Time to descend by dz (> 0) at constant acceleration: the smallest positive root of 1/2 at^2 + vt + dz = 0.
	 *
	 * @param fallback  returned if there is no positive root (it then lies beyond the tentative step)
	 */
	private static double timeToAltitude(double dz, double v, double a, double fallback) {
		if (Math.abs(a) < MathUtil.EPSILON) {
			return (v < 0) ? -dz / v : fallback;
		}
		final double disc = v * v - 2 * a * dz;
		if (disc < 0) {
			return fallback;
		}
		final double sq = Math.sqrt(disc);
		final double t1 = (-v - sq) / a;
		final double t2 = (-v + sq) / a;
		double t = Double.NaN;
		for (double r : new double[] { t1, t2 }) {
			if (r > 0 && !(r >= t)) {
				t = r;
			}
		}
		return Double.isNaN(t) ? fallback : t;
	}

	@Override
	public void step(SimulationStatus status, double maxTimeStep) throws SimulationException {
		
		status.storeData();

		// get flight conditions and calculate acceleration
		calculateFlightConditions(status, store);
		FlightConditions flightConditions = store.flightConditions;
		flightConditions.setAOA(Double.NaN);
		flightConditions.setRollRate(Double.NaN);
		flightConditions.setPitchRate(Double.NaN);
		flightConditions.setYawRate(Double.NaN);
		
		calculateAcceleration(status, store);

		// If the max time step was NaN, this is the final acceleration update
		// upon ground hit.  We need to save the acceleration data, then update
		// the status to reflect the fact we're laying on the ground. This final
		// status won't get written to the FlightDataBranch unless there are
		// events after landing
		if (Double.isNaN(maxTimeStep)) {
			store.timeStep = Double.NaN;
			store.storeData(status);
			storeAttitudeUnknown(status);
			
			landedValues(status, store);
			return;
		}

		// Select tentative time step
		store.timeStep = RECOVERY_TIME_STEP;

		// adjust based on acceleration
		CoordinateIF linearAcceleration = store.accelerationData.getLinearAccelerationWC();
		final double absAccel = linearAcceleration.length();
		if (absAccel > MathUtil.EPSILON) {
			store.timeStep = Math.min(store.timeStep, 1.0/absAccel);
		}

		// Honor max step size passed in.  If the time to next event is greater than our minimum
		// we'll set our next step to just before it in order to better capture discontinuities in things like chute opening
		if (maxTimeStep < store.timeStep) {
			if (maxTimeStep > MIN_TIME_STEP) {
				store.timeStep = maxTimeStep - MIN_TIME_STEP;
			} else {
				store.timeStep = maxTimeStep;
			}
		}

		// but don't let it get *too* small
		store.timeStep = Math.max(store.timeStep, MIN_TIME_STEP);
		log.trace("timeStep is " + store.timeStep);
		
		// Perform Euler integration
		EulerValues newVals = eulerIntegrate(status.getRocketPosition(), status.getRocketVelocity(), linearAcceleration, store.timeStep);

		// Check to see if z or either of its first two derivatives have changed sign and recalculate
		// time step to point of change if so
		// z   -- ground hit
		// z'  -- apogee
		// z'' -- possible oscillation building up in descent rate
		// Note that it's virtually impossible for apogee to occur on the same
		// step as either ground hit or descent rate inflection, and if we get a ground hit
		// any descent rate inflection won't matter
		final double a = linearAcceleration.getZ();
		final double v = status.getRocketVelocity().getZ();
		final double z = status.getRocketPosition().getZ();
		double t = store.timeStep;
		
		double deployAltitude = nextDeploymentAltitudeBelow(status, z);
		if (!(newVals.pos.getZ() < deployAltitude)) {
			deployAltitude = Double.NaN;
		}
		if (!Double.isNaN(deployAltitude)) {
			// If I pass the altitude at which a recovery device is to deploy, the new timestep is the time to
			// reach it, the solution of 1/2 at^2 + vt + z = deployAltitude
			t = timeToAltitude(z - deployAltitude, v, a, store.timeStep);
			log.trace("deployment altitude changes timeStep to " + t);
		} else if (newVals.pos.getZ() < 0) {
			// If I've hit the ground, the new timestep is the solution of
			// 1/2 at^2 + vt + z = 0
			t = (-v - Math.sqrt(v*v - 2*a*z))/a;
			log.trace("ground hit changes timeStep to " + t);
		} else if (v * newVals.vel.getZ() < 0) {
			// If I've got apogee, the new timestep is the solution of
			// v + at = 0
			t = Math.abs(v / a);
			log.trace("apogee changes timeStep to " + t);
		} else {
			// Use jerk to estimate accleration at end of time step.  Don't really need to redo all the atmospheric
			// calculations to get it "right"; this will be close enough for our purposes.
			// use chain rule to compute jerk
			// dA/dT = dA/dV * dV/dT
			final double CdA = store.forces.getCD() * status.getConfiguration().getReferenceArea();
			final AtmosphericConditions atmosphericConditions = store.flightConditions.getAtmosphericConditions();
			final CoordinateIF airSpeed = status.getRocketVelocity().add(store.windVelocity);
			final double dFdV = CdA * atmosphericConditions.getDensity() * airSpeed.length();
			CoordinateIF dAdV = Coordinate.ZERO;
			if (airSpeed.length() > MathUtil.EPSILON) {
				dAdV = airSpeed.normalize().multiply(dFdV / store.rocketMass.getMass());
			}
			final CoordinateIF jerk = linearAcceleration.multiply(dAdV);
			final CoordinateIF newAcceleration = linearAcceleration.add(jerk.multiply(store.timeStep));

			// If acceleration is appreciably different from 0, and changes sign during the time
			// step, oscillation is building up.
			if (newAcceleration.getZ() * linearAcceleration.getZ() < -MathUtil.EPSILON) {
				// If acceleration oscillation is building up, the new timestep is the solution of
				// a + j*t = 0
				t = Math.abs(a / jerk.getZ());
				log.trace("oscillation avoidance changes timeStep to " + t);
			}
		}

		// once again, make sure new timestep isn't *too* small
		t = Math.max(t, MIN_TIME_STEP);

		// recalculate Euler integration for position and velocity if necessary.
		if (Math.abs(t - store.timeStep) > MathUtil.EPSILON) {
			store.timeStep = t;

			if (maxTimeStep - store.timeStep < MIN_TIME_STEP) {
				store.timeStep = maxTimeStep;
			}

			newVals = eulerIntegrate(status.getRocketPosition(), status.getRocketVelocity(), linearAcceleration, store.timeStep);

			// If we just landed chop off rounding error
			if (Math.abs(newVals.pos.getZ()) < MathUtil.EPSILON) {
				newVals.pos = newVals.pos.setZ(0);
			}
			// Likewise at a deployment altitude, so that the step's altitude event sees the crossing
			if (!Double.isNaN(deployAltitude) && Math.abs(newVals.pos.getZ() - deployAltitude) < MathUtil.EPSILON) {
				newVals.pos = newVals.pos.setZ(deployAltitude);
			}
		}

		status.setSimulationTime(status.getSimulationTime() + store.timeStep);

		status.setRocketPosition(newVals.pos);
		status.setRocketVelocity(newVals.vel);

		// Update the world coordinate
		WorldCoordinate w = status.getSimulationConditions().getLaunchSite();
		w = status.getSimulationConditions().getGeodeticComputation().addCoordinate(w, status.getRocketPosition());
		status.setRocketWorldPosition(w);

		// Store values calculated for time step
		// On our last step (after landing) we'll set our timeStep to NaN
		if (Double.isNaN(maxTimeStep)) {
			store.timeStep = maxTimeStep;
		}
		store.storeData(status);
		storeAttitudeUnknown(status);
	}

	/**
	 * This stepper does not integrate the rocket's attitude, so the values that depend on it are unknown, like the
	 * rates (the orientation it holds is the one at the start of descent).
	 */
	private static void storeAttitudeUnknown(SimulationStatus status) {
		FlightDataBranch data = status.getFlightDataBranch();
		data.setValue(FlightDataType.TYPE_ORIENTATION_THETA, Double.NaN);
		data.setValue(FlightDataType.TYPE_ORIENTATION_PHI, Double.NaN);
		data.setValue(FlightDataType.TYPE_ACCELERATION_BODYX, Double.NaN);
		data.setValue(FlightDataType.TYPE_ACCELERATION_BODYY, Double.NaN);
		data.setValue(FlightDataType.TYPE_ACCELERATION_BODYZ, Double.NaN);
	}

	@Override
	void calculateAcceleration(SimulationStatus status, DataStore store) throws SimulationException {
		store.thrustForce = 0;
		
		// note some of our forces don't end up getting set, so they're all NaN.
		AerodynamicForces forces = new AerodynamicForces();
		double cd = computeCD(status);
		forces.setCD(cd);
		forces.setCDaxial(cd);
		forces.setFrictionCD(0);
		forces.setPressureCD(cd);
		forces.setBaseCD(0);

		// Allow listeners to adjust recovery and tumble aerodynamics as they can in RK4/RK6.
		store.forces = SimulationListenerHelper.firePostAerodynamicCalculation(status, forces);

		AtmosphericConditions atmosphericConditions = store.flightConditions.getAtmosphericConditions();
		
		//// airSpeed
		CoordinateIF airSpeed = airSpeedScratch.set(status.getRocketVelocity());
		airSpeed.add(store.windVelocity);
		double length = airSpeed.length();
		
		// Compute drag force
		//final double mach = length / atmosphericConditions.getMachSpeed();
		final double CdA = store.forces.getCD() * status.getConfiguration().getReferenceArea();

		store.dragForce = 0.5 * CdA * atmosphericConditions.getDensity() * airSpeed.length2();

		RigidBody structureMassData = calculateStructureMass(status);
		store.motorMass = calculateMotorMass(status);
		store.rocketMass = structureMassData.add( store.motorMass );

		if (store.rocketMass.getMass() < MathUtil.EPSILON) {
			status.abortSimulation(SimulationAbort.Cause.ACTIVE_MASS_ZERO);
		}

		//final double Re = length *
		//	status.getConfiguration().getLengthAerodynamic() /
		//	atmosphericConditions.getKinematicViscosity();

		// Compute drag acceleration
		accelerationScratch.clear();
		MutableCoordinate linearAccelerationMutable = accelerationScratch;
		if (length > MathUtil.EPSILON) {
			linearAccelerationMutable.set(airSpeed)
					.normalize()
					.multiply(-store.dragForce / store.rocketMass.getMass());
		}
		
		// Add effect of gravity
		store.gravity = modelGravity(status);
		linearAccelerationMutable.sub(0, 0, store.gravity);

		// Add coriolis acceleration
		store.coriolisAcceleration = status.getSimulationConditions().getGeodeticComputation().getCoriolisAcceleration(
				status.getRocketWorldPosition(), status.getRocketVelocity());
		linearAccelerationMutable.add(store.coriolisAcceleration);

		CoordinateIF linearAcceleration = linearAccelerationMutable.toImmutable();

		store.accelerationData = new AccelerationData(null, null, linearAcceleration, Coordinate.NUL, status.getRocketOrientationQuaternion());
	}

	private static class EulerValues {
		/** linear velocity */
		public CoordinateIF vel;
		/** position */
		public CoordinateIF pos;
	}

	private EulerValues eulerIntegrate(CoordinateIF pos, CoordinateIF v, CoordinateIF a, double timeStep) {
		EulerValues result = new EulerValues();

		result.vel = v.add(a.multiply(timeStep));
		result.pos = pos.add(v.multiply(timeStep)).add(a.multiply(MathUtil.pow2(timeStep) / 2.0));

		return result;
	}
}
