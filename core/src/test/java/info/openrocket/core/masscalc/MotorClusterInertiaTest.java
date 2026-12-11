package info.openrocket.core.masscalc;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import info.openrocket.core.motor.Motor;
import info.openrocket.core.motor.MotorConfiguration;
import info.openrocket.core.rocketcomponent.AxialStage;
import info.openrocket.core.rocketcomponent.BodyTube;
import info.openrocket.core.rocketcomponent.ClusterConfiguration;
import info.openrocket.core.rocketcomponent.FlightConfiguration;
import info.openrocket.core.rocketcomponent.FlightConfigurationId;
import info.openrocket.core.rocketcomponent.InnerTube;
import info.openrocket.core.rocketcomponent.Rocket;
import info.openrocket.core.rocketcomponent.position.AxialMethod;
import info.openrocket.core.util.BaseTestCase;
import info.openrocket.core.util.TestRockets;

/**
 * Mass properties of the motors in clustered and radially offset motor mounts. The reference treats each motor
 * as a body at its own position with its own unit inertias (from the motor configuration), combined by hand
 * with the parallel-axis theorem: about the cluster CG, a motor at (y, z) adds m(y^2 + z^2) to Ixx, m z^2 to
 * Iyy and m y^2 to Izz.
 */
public class MotorClusterInertiaTest extends BaseTestCase {
	private static final double EPS = 1e-12;
	private static final FlightConfigurationId FCID = new FlightConfigurationId();

	private InnerTube mount;
	private FlightConfiguration config;
	private MotorConfiguration motorConfig;

	private void build(ClusterConfiguration cluster, double radialPosition, double radialDirection) {
		Rocket rocket = new Rocket();
		AxialStage stage = new AxialStage();
		rocket.addChild(stage);
		BodyTube body = new BodyTube(0.6, 0.05, 0.001);
		stage.addChild(body);

		mount = new InnerTube();
		mount.setAxialMethod(AxialMethod.BOTTOM);
		mount.setAxialOffset(0);
		mount.setLength(0.1);
		mount.setOuterRadius(0.0095);
		mount.setThickness(0.0005);
		mount.setClusterConfiguration(cluster);
		// Tubes 30% further apart than touching
		mount.setClusterScale(1.3);
		mount.setRadialPosition(radialPosition);
		mount.setRadialDirection(radialDirection);
		mount.setMotorMount(true);
		body.addChild(mount);

		motorConfig = new MotorConfiguration(mount, FCID);
		Motor motor = TestRockets.generateMotor_C6_18mm();
		motorConfig.setMotor(motor);
		mount.setMotorConfig(motorConfig, FCID);

		rocket.createFlightConfiguration(FCID);
		config = rocket.getFlightConfiguration(FCID);
		config.setAllStages();
	}

	private double eachMass() {
		return motorConfig.getMotor().getTotalMass(0);
	}

	/** A single motor in a radially offset mount sits at the mount's offset, not on the rocket axis. */
	@ParameterizedTest
	@ValueSource(doubles = { 0, Math.PI / 2, 2.0 })
	public void testSingleOffsetMotorAtMountOffset(double direction) {
		final double r = 0.02;
		build(ClusterConfiguration.SINGLE, r, direction);
		RigidBody motors = MassCalculator.calculateMotor(config);

		final double m = eachMass();
		assertEquals(m, motors.getMass(), EPS);
		assertEquals(r * Math.cos(direction), motors.getCM().getY(), EPS, "CG y");
		assertEquals(r * Math.sin(direction), motors.getCM().getZ(), EPS, "CG z");
		// About its own CG, a single motor has only its own inertia
		assertEquals(m * motorConfig.getUnitRotationalInertia(), motors.getIxx(), EPS, "Ixx");
		assertEquals(m * motorConfig.getUnitLongitudinalInertia(), motors.getIyy(), EPS, "Iyy");
	}

	/** The axial CG does not depend on the radial offset. */
	@Test
	public void testOffsetDoesNotMoveAxialCG() {
		build(ClusterConfiguration.SINGLE, 0, 0);
		double centred = MassCalculator.calculateMotor(config).getCM().getX();
		build(ClusterConfiguration.SINGLE, 0.02, 1.0);
		assertEquals(centred, MassCalculator.calculateMotor(config).getCM().getX(), EPS);
	}

	/**
	 * A 4-ring of motors at (+-s/2, +-s/2), s = centre spacing: every motor is at s/2 from both transverse axes, so each adds
	 * m s^2/2 to Ixx and m s^2/4 to Iyy (and to Izz).
	 */
	@Test
	public void testFourRingClusterInertia() {
		build(ClusterConfiguration.CONFIGURATIONS[5], 0, 0);
		final double s = mount.getClusterSeparation();
		assertEquals(4, mount.getInstanceCount());
		RigidBody motors = MassCalculator.calculateMotor(config);

		final double m = eachMass();
		assertEquals(4 * m, motors.getMass(), EPS);
		assertEquals(0, motors.getCM().getY(), EPS);
		assertEquals(0, motors.getCM().getZ(), EPS);
		assertEquals(4 * m * (motorConfig.getUnitRotationalInertia() + s * s / 2), motors.getIxx(), EPS, "Ixx");
		assertEquals(4 * m * (motorConfig.getUnitLongitudinalInertia() + s * s / 4), motors.getIyy(), EPS, "Iyy");
	}

	/**
	 * An offset 4-ring: the motors' spread is about the cluster's own CG, which is at the mount offset. The
	 * offset itself is a CG position, not part of the cluster's inertia about its CG.
	 */
	@Test
	public void testOffsetFourRingClusterInertia() {
		final double r = 0.015;
		build(ClusterConfiguration.CONFIGURATIONS[5], r, 0);
		final double s = mount.getClusterSeparation();
		RigidBody motors = MassCalculator.calculateMotor(config);

		final double m = eachMass();
		assertEquals(r, motors.getCM().getY(), EPS, "CG y");
		assertEquals(0, motors.getCM().getZ(), EPS, "CG z");
		assertEquals(4 * m * (motorConfig.getUnitRotationalInertia() + s * s / 2), motors.getIxx(), EPS, "Ixx");
		assertEquals(4 * m * (motorConfig.getUnitLongitudinalInertia() + s * s / 4), motors.getIyy(), EPS, "Iyy");
	}
}
