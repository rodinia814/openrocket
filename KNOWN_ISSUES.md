# Known issues and limitations

Limitations of this fork's models that are known and deliberately not addressed yet. Each entry says what the
limitation is, what it affects, what the code does today, and what fixing it would take, so the work can be picked up
later.

## Flight dynamics: one transverse moment of inertia for pitch and yaw

**What:** The 6-DOF simulation treats the rocket as axisymmetric in its rotational dynamics. It uses a single
transverse moment of inertia for both pitch and yaw: `RigidBody.getLongitudinalInertia()`, the mean of Iyy and Izz.

**Affects:** Rockets whose mass is not symmetric about the axis in a way that makes Iyy and Izz differ:
- two side boosters or two pods in one plane;
- an off-centre payload;
- a single launch lug or a single line of rail buttons.

Rockets that are axisymmetric, or have three-fold or higher symmetry (3 or more fins, pods or boosters, ring
clusters), have Iyy = Izz and are not affected.

For an affected rocket, the inertia used is too low in one plane and too high in the other. For two side boosters
in one plane the difference can be large. For small off-axis masses it is negligible: 10 g at 8 mm on an Estes
Alpha III changes the inertia by 0.16%.

**Current behaviour:**
- The mass calculation computes the true Ixx, Iyy and Izz about the rocket's CG (`MassCalculation`, `RigidBody`).
- The simulation divides both the pitch and the yaw moment by the mean (`AbstractRKSimulationStepper`, around line
  327), so the result does not depend on which way the off-axis parts point.
- Before this fork's fix (backlog MA-8), Iyy alone was used, and rotating a payload by 90° changed the simulated
  flight.

**What a full fix would need:**
- Separate pitch and yaw inertias, applied about the body axes they belong to as the rocket rolls.
- Products of inertia (Iyz and the others). `RigidBody` stores a diagonal inertia only, which is exact only when the
  principal axes are the body axes.
- The CG's lateral offset. Off-axis mass moves the CG off the thrust line and the aerodynamic axis, which creates
  moments the axisymmetric model treats as zero.
- Validation data for asymmetric configurations.

This is an extension of the flight model (asymmetric rigid-body dynamics), not a correction, and it would change
results for every affected rocket.

The same averaging is used inside components: a fin set, tube fin set or cluster with only two instances in one plane
reports the mean of its Iyy and Izz as its single transverse unit inertia.

## Flight dynamics: lateral CG offset is ignored

**What:** Only the CG's axial position enters the moment balance (`AbstractRKSimulationStepper`, around lines
318-334). An off-axis mass moves the CG off the thrust line and the aerodynamic axis, which would cause a trim angle
and coupling; the simulation leaves this out.

**Affects:** Rockets with off-centre payloads or other uneven lateral mass. A rough estimate, not simulated: 10 g at
8 mm on an Estes Alpha III (CG offset about 1.4 mm) would trim at about 6° at 20 m/s and under 0.5° at 80 m/s.

**What a fix would need:** a thrust × lateral-offset moment and the matching aerodynamic moment arms, then a bounded
study (for example with a simulation listener that injects the thrust moment) to see whether the effect matters for
hobby rockets. It belongs with the asymmetric-dynamics work above.

## Mass overrides: a subassembly CG override assumes a rigid move

**What:** Overriding the CG of a component together with its subcomponents moves all of their modelled masses
rigidly so that their combined CG is at the override. Their inertia about their own CG stays as modelled.

**Why:** A measured CG says nothing about how the mass is distributed. A rigid move is the same assumption the mass
override already makes (keep the modelled distribution and rescale it), and it equals physically moving the
subassembly.

**Limitation:** If the real distribution differs from the model (for example, ballast added at one end to move the
CG), the computed inertia is wrong by the difference. There is no input for a measured moment of inertia.

**What a fix would need:** a moment-of-inertia override (roll and pitch/yaw) alongside the mass and CG overrides,
with file format support.

## Aerodynamics: tube fin set forces do not scale with the number of tubes

**What:** In `TubeFinSetCalc`, the tube count is read but not used. The normal-force slope, and the roll forcing and
damping derived from it, come from one expression (`cnaconst`) whatever the number of tubes. It is not established
whether that expression is meant to represent the whole set or one tube.

**Affects:** Rockets with tube fins: CP, stability and roll behaviour as the tube count changes. The roll damping's
missing moment arm has been fixed (backlog AE-6); this question is separate.

**What a fix would need:** the source or derivation of the tube fin normal-force model, and reference data (wind
tunnel or published results) for 3-, 4- and 6-tube sets.

## Aerodynamics: tube fins add no pitch or yaw damping

**What:** The pitch and yaw damping moment (technical documentation, "Pitch damping moment") has a term for the body
and one for flat fins, 0.6 N A_fin xi^3 with N capped at 4 because fins seen edge-on meet no crossflow. Tube fins
are not flat fins and get no term, so a rocket stabilised by tube fins is damped by its body alone.

**Affects:** The rate at which pitch oscillations die out near apogee. Adding a plausible term changed no measured
flight result (backlog AE-2), since the damping is significant only at very low speed.

**What a fix would need:** a model for a tube in crossflow: whether to treat each tube as a cylinder (C_D about 1.1
on its projected area 2 R L, as the documentation does for the body) or as a flat fin of that area, and how many
tubes count as exposed, since a tube presents the same face from every direction but may be shaded by the body and
by the other tubes.

## Aerodynamics: subsonic pressure drag of stubby tangent nose cones

**What:** For nose cones that meet the body tangentially (Haack, ellipsoid, tangent ogive), the documented model gives
no low-speed pressure drag; any pressure drag comes from the drag-rise curve as the flow approaches Mach 1. That curve
is based on data for fineness ratios 2-5 and is extrapolated outside that range.

**Affects:** Very short (fineness about 1) tangent noses, whose real subsonic pressure drag is not zero. At fineness 1
the shapes already diverge at Mach 0.6 (ogive 0.100, ellipsoid 0.083), while a Haack nose stays at 0 up to Mach 0.9.

**What a fix would need:** reference data for low-fineness tangent noses, and a decision on how to extend the model
below fineness 2.

## Aerodynamics: fin roll damping stall cap applies at supersonic speed

**What:** When the fin tips meet the air at more than 15 degrees because of roll, the roll damping is computed by a
branch that caps each spanwise strip's angle at 15 degrees and uses subsonic thin-airfoil lift (2 pi / beta). The
branch is chosen before the Mach number is considered, so at supersonic speed it replaces the Busemann
(second-order supersonic) roll damping. At Mach 2 with a 20 degree tip angle the result is 2.3 times the Busemann
value.

**Affects:** Supersonic flight with roll rates high enough for 15 degree tip angles, which is rare.

**Upstream:** reported as [#3533](https://github.com/openrocket/openrocket/issues/3533), which also noted the inconsistent strip spacing in this branch (fixed here).

**What a fix would need:** a decision on the supersonic model at large strip angles: whether a stall cap applies
there at all, and at what angle (supersonic fins do not stall the way subsonic ones do).

## Simulation: thrust-curve points closer than the minimum time step

**What:** The integrator aims to end a step at every point of each motor's thrust curve, but never takes a step
shorter than a twentieth of the time step (`AbstractRKSimulationStepper.selectTimeStep`, documented in its comment).
A curve point closer than that to the previous step end is stepped over rather than hit exactly.

**Affects:** Thrust curves with very closely spaced points; the error is limited to one short step.

**What a fix would need:** allowing shorter steps for thrust-curve corners, at the cost of more steps per flight.

## Simulation: launch guide clearance uses the length entered

**What:** The rocket is taken to leave the guide when it has travelled the launch rod length set in the simulation
options, as from a tower. On a rod or rail the rocket is released earlier, when its aft-most launch lug or rail
button passes the top, so with the physical rod length entered the velocity off the rod is overstated (8% for the
simple lugged example in the backlog's measurement). The simulation editor now shows, below the rod length, how far
the aft-most guide is above the tail and the shorter length at which the rocket would leave a rod or rail of the
length entered; entering that length gives the right clearance.

**Why not automatic:** applying it needs to know the launcher (a rocket with lugs or buttons may fly from a tower),
which would mean a new per-simulation setting in the `.ork` file, and a choice of which guide ends the guidance (the
aft-most one, as reported here, or, as upstream feature request
[#2507](https://github.com/openrocket/openrocket/issues/2507) proposes, the second from the bottom, after which the
rocket can pivot about the last guide).

## Simulation: the random seed of a stored result is not always saved

**What:** A simulation's random seed (wind turbulence) is saved in the `.ork` file only when one is set; otherwise a
new seed is drawn for every run and not recorded, so a stored result cannot always be reproduced exactly (rerunning the backlog's example moved apogee by 0.074 m, 0.15%).

**Why not changed:** recording it would add to the `.ork` file structure, which this fork does not change.

## Listeners: a mass supplied by a simulation listener is counted twice

**What:** The simulator asks the mass listener hooks twice for every evaluation, once for the structure and once for
the motors, without saying which, and adds the answers. A listener that supplies the whole rocket's mass is therefore
counted twice. Only custom listeners that override mass are affected; the contract is documented in the simulation
extensions guide.

**What a fix would need:** a structure/motor argument for the hooks, which changes the listener interface that
plugins implement.

## Files: mass components saved by older versions

**What:** Older versions (upstream issue `#3398`, fixed here) saved an overridden mass component's override as its
own mass. Such files still hold the override value in place of the mass the user entered, and it cannot be recovered
automatically: if the override is later turned off, the component shows the override value.

**What a fix would need:** nothing automatic is possible; the user has to re-enter the mass.
