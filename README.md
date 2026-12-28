![OpenRocket banner](.github/banner.png)

> [!NOTE]
> **This is a personal fork of [OpenRocket](https://github.com/openrocket/openrocket).** It follows the upstream `unstable` branch and adds fixes that are not (yet) in OpenRocket itself. Its default branch is `unstable`. For official releases, documentation and support, use the [upstream project](https://github.com/openrocket/openrocket). Issue and pull request numbers below refer to the upstream repository and describe their status when they were added here.
>
> **No installers or prebuilt JAR files are provided for this fork.** The installers linked below are upstream's official releases and do not include these changes. To use them, clone or fork this repository and build it yourself, for example with `./gradlew shadowJar`, which puts a runnable JAR in `build/libs` (see [Building and releasing](docs/source/dev_guide/building_releasing.rst)).

## About this fork

**Upstream pull requests merged early**

- [#3516](https://github.com/openrocket/openrocket/pull/3516): default wall thickness of new tube couplers and engine blocks, which had no mass (fixes [#2454](https://github.com/openrocket/openrocket/issues/2454)).
- [#3287](https://github.com/openrocket/openrocket/pull/3287): airframe continuity warnings no longer depend on the chosen units (fixes [#3285](https://github.com/openrocket/openrocket/issues/3285)).
- [#3421](https://github.com/openrocket/openrocket/pull/3421): material localization keys (related to [#3417](https://github.com/openrocket/openrocket/issues/3417)).
- [#3473](https://github.com/openrocket/openrocket/pull/3473): CP and stability margin consistent with the applied forces past fin stall, and tumble detection timed from the natural frequency.

**Fixes made in this fork**

- Cancelling a save no longer deletes the existing design file.
- A mass component with a mass override keeps its own mass on saving instead of having it replaced by the override ([#3398](https://github.com/openrocket/openrocket/issues/3398)). Made here first and now in upstream ([#3540](https://github.com/openrocket/openrocket/pull/3540)).
- A mass or CD override that came with a database part and was turned off stays off when the design is reopened.
- A part whose database entry has changed since the design was saved gets a warning that says so, instead of one saying the part isn't in the database.
- A mass object's packed length no longer depends on getter order ([#3399](https://github.com/openrocket/openrocket/issues/3399)).
- Automatic centering rings get one hole per clustered or offset inner tube, with matching mass, CG and inertia ([#3051](https://github.com/openrocket/openrocket/issues/3051), [#870](https://github.com/openrocket/openrocket/issues/870)).
- Fins lose their normal force when flying tail-first, and pitch damping is no longer capped at the static restoring moment.
- Ctrl+scroll zooms only the X axis of simulation plots again ([#3534](https://github.com/openrocket/openrocket/issues/3534)).
- "Convert to freeform" keeps the CD override, fillets, tab offset and fin rotation (related to [#930](https://github.com/openrocket/openrocket/issues/930)).
- Saved deployment speed warnings reload in the user's units ([#2475](https://github.com/openrocket/openrocket/issues/2475)).
- Motor delays of 90 s or more in the motor database are treated as plugged ([#3480](https://github.com/openrocket/openrocket/issues/3480)).
- A simulation extension or listener that changes a component during the flight, like the RollControl example turning its fins, is now flown with that change: the fins are placed where the change puts them, and the mass, CG and inertia follow it, instead of staying as they were at launch.
- Setting a deployment, separation or ignition default in the flight configuration panels now marks the simulations of every configuration that uses the default as outdated, not just the selected one's.
- Showing all stages at once, as printing the design report does, now marks the configuration's simulations as outdated and updates its length.
- A motor's thrust curve embedded in a saved design is written in full, so a design whose motor is not in the motor database (such as Estes A10) keeps it on loading instead of losing it.
- Rounding an infinite value with a general unit returns it unchanged instead of looping forever. Nothing in the program is known to round an infinite value, so this is a safeguard, not a fix for a hang a user could reach.
- A parachute, streamer, shock cord or mass component that sticks out of the airframe now counts toward the rocket's length and the figure's extents, at every instance.
- Component dialogs: the inner tube's cluster separation remembers the Relative choice, the parachute's radial Reset button shows a proper tooltip, and rail button rotation stops at ±180°. A stage's Separation tab now has the altitude for the specific altitude separation events, which could only be set per flight configuration before.
- Splitting an inner tube cluster inside a pod or booster set gives one tube per cluster position, each where it was, instead of one per pod moved by the pod's offset.
- Scaling the design now scales tube fin sets, and keeps rail buttons and launch lugs the same size so they still fit the launcher; only their placement scales.
- Adding a stage with "Insert here" while a booster set, or something in one, is selected now puts the new stage after the selected stage instead of at the top of the rocket.
- The component preset chooser's "match fore diameter" filter now matches a flipped nose cone's base against the aft diameter of the component before it.
- Reset ignition in the flight configuration panel takes the motor mount's default ignition again, instead of leaving an explicit "automatic, 0 s" ignition.
- The multi-level wind table keeps the levels in altitude order when a level's altitude changes, so the wind is no longer read between the wrong levels until the design is reloaded, and Delete removes only that row's level when two levels share an altitude.
- Importing wind levels from a CSV file works with Space and Tab separators and with a typed separator such as `|`, no longer saves the export field separator as the word SPACE or TAB, and keeps the existing levels when the file cannot be imported instead of resetting them to one level.

**Corrections from a physics and output audit**

- Mass and inertia: subassembly mass and CG overrides, clustered and offset motors, components with several instances, tube fin sets and transition shoulder caps now give the correct mass properties, and pitch and yaw use the mean of the two transverse inertias.
- Flight events: apogee is timed at the peak; an altitude-triggered (dual-deploy) recovery device opens at its set altitude whatever the time step; launch guide clearance and the velocity off the rod are taken when the guide length has been travelled (related to [#2507](https://github.com/openrocket/openrocket/issues/2507)); the integration steps follow the thrust curves of motors ignited after launch.
- Aerodynamics: blunter power series (n ≥ 0.5) and parabolic (K′ < 1) nose cones, which meet the body at an angle, now have subsonic pressure drag; rail button drag is no longer scaled twice for stagnation pressure; fin roll damping is integrated the same way in every branch (related to [#3533](https://github.com/openrocket/openrocket/issues/3533)), and tube fin roll damping includes its moment arm; a CD override no longer changes the friction drag of other components.
- Outputs: orientation θ is labelled as the elevation it holds; orientation and body accelerations are left empty under a parachute instead of repeating the last attitude; the 3D flight animation points the rocket along its recorded attitude; motor delays from `.eng` and `.rse` files are read like the motor database's (related to [#3480](https://github.com/openrocket/openrocket/issues/3480)); launch sites below sea level get a proper atmosphere; a listener's effect on a simulation is logged once instead of every step.
- Launch guides: the simulation releases the rocket where its design says, instead of after the whole rod length: when the last launch lug leaves a rod, or when the second rail button from the bottom leaves a rail. The velocity off the rod was too high before. The simulation editor shows the guided length (related to [#2507](https://github.com/openrocket/openrocket/issues/2507)).
- Files: a zipped design is found wherever it is in the archive. The fix that keeps `&` or `<` in a custom expression, or in a document material's name, from making the saved design unloadable was made here first and is now in upstream ([#3539](https://github.com/openrocket/openrocket/pull/3539)).
- Documentation: what the orientation and body acceleration values are (related to [#2980](https://github.com/openrocket/openrocket/issues/2980)), how the mass listener hooks are called, the precision of stored simulation results (related to [#3142](https://github.com/openrocket/openrocket/issues/3142)), and the current launch lug drag model.

Limitations found but not changed, because they need a modelling decision, are listed in [KNOWN_ISSUES.md](KNOWN_ISSUES.md).

Each fix has a regression test, and tests check that every field the `.ork` reader loads survives saving and reloading. Details are in this fork's pull requests.

--------

![Build Status](https://github.com/openrocket/openrocket/actions/workflows/build.yml/badge.svg)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](https://www.gnu.org/licenses/gpl-3.0)
![GitHub release](https://img.shields.io/github/v/release/openrocket/openrocket)
![Downloads latest](https://img.shields.io/github/downloads-pre/openrocket/openrocket/latest/total)
[![Read the Docs](https://readthedocs.org/projects/openrocket/badge/?version=latest)](https://openrocket.readthedocs.io/en/latest/)
[![snap release](https://snapcraft.io/openrocket/badge.svg)](https://snapcraft.io/openrocket)
![Chocolatey release](https://img.shields.io/chocolatey/v/openrocket)
[![Maven Central](https://maven-badges.sml.io/sonatype-central/info.openrocket/core/badge.svg)](https://maven-badges.sml.io/sonatype-central/info.openrocket/core/)
[![Crowdin](https://badges.crowdin.net/openrocket/localized.svg)](https://crowdin.com/project/openrocket)
[![Join our Discord server!](https://img.shields.io/discord/1073297014814691328?logo=discord)](https://discord.gg/qD2G5v2FAw)

OpenRocket is a free, fully featured model rocket simulator that allows you to design and simulate your rockets before actually building and flying them.

![Four designs rendered in OpenRocket: Atemis, Vortikon, a parallel-booster rocket, and a tube-fin rocket](docs/source/img/showcase/rocket-gallery.jpg)

Explore scale models, detailed decals, pods, staging, and unusual fin shapes. [Browse the gallery](docs/source/introduction/gallery.rst) or [watch Vortikon rotate](docs/source/_static/media/vortikon-rotation.mp4).

--------

## 💾 Installers

You can find the OpenRocket installers [here](https://openrocket.info/downloads.html).

Release notes are available on each [release's page](https://github.com/openrocket/openrocket/releases) or on [our website](https://openrocket.info/release_notes.html).

## 🛠️ Design, Visualize, and Analyze

1. **Design** your rockets using a rich selection of built-in components:
   ![Three-stage rocket - 2D](.github/OpenRocket_home_2D.png)

2. **Visualize** your masterpiece in 3D:
   ![Three-stage rocket - 3D Finished view](.github/OpenRocket_home_3D.png)

3. **Plot & Analyze** your simulation results for precision and improvements:
   ![Three-stage rocket - sustainer altitude and vertical velocity during ascent](.github/OpenRocket_sim.png)

### Choose your theme

![The same three-stage rocket shown in OpenRocket's Light, Dark, and Dark High Contrast themes](docs/source/img/showcase/themes.gif)

## 🌟 Features

- **Six-degree-of-freedom flight simulation**
- **Automatic design optimization**
- **Realtime simulated altitude, velocity, and acceleration display**
- **Staging and clustering support**
- **Export to other simulation programs (RockSim, RASAero II)**
- **Export component(s) to OBJ file for 3D printing or SVG for laser cutting**
- **Cross-platform (Java-based)**

... plus many more

📖 Read more on [our website](https://openrocket.info/).

OpenRocket does not collect telemetry or upload rocket designs. It makes network requests for user-facing functions such as checking for application and motor-database updates, opening online resources, and submitting a bug report when requested by the user. Internet access can be disabled in the application preferences.

## 📖 Documentation

You can find our documentation on [ReadTheDocs](https://openrocket.readthedocs.io/en/latest/).

## 🚀 Getting started

**Check out [our documentation](https://openrocket.readthedocs.io/en/latest/setup/getting_started.html) for a detailled guide on how to get started.**

The easiest way to get familiar with OpenRocket is to open one of our in-program example designs:

<img src=".github/getting-started.png" alt="OpenRocket workspace with File → Open example expanded" width="800">

Dive into the essentials: adjust component dimensions, plot a simulation, swap out motors, and more. Explore the impact of your changes and, most importantly, enjoy the process! 😊

---

## 📐 OpenRocket-related Projects & Tools
*Note: If you have an OpenRocket-related project you would like included in the list, you can file a new issue for it.*

### Core Projects
| Project                                                                               | Type             | Description                                                    |
|---------------------------------------------------------------------------------------|------------------|----------------------------------------------------------------|
| [openrocket/openrocket](https://github.com/openrocket/openrocket)                     | Core project     | Main simulator (Java)                                          |
| [openrocket/openrocket.github.io](https://github.com/openrocket/openrocket.github.io) | Website source   | Website content (Jekyll)                                       |
| [openrocket/openrocket-database](https://github.com/openrocket/openrocket-database)   | Data enhancement | Expanded parts catalog (originally [dbcook/openrocket-database](https://github.com/dbcook/openrocket-database)) |

### Integration & Scripting
| Project                                                                                 | Type                       | Description                                                                         |
|-----------------------------------------------------------------------------------------|----------------------------|-------------------------------------------------------------------------------------|
| [openrocket/orhelper](https://github.com/openrocket/orhelper)                           | Integration (Python)       | Python scripting/module for OpenRocket (via JPype) (forked from [SilentSys/orhelper](https://github.com/SilentSys/orhelper)) |
| [RocketPy-Team/RocketSerializer](https://github.com/RocketPy-Team/RocketSerializer)     | Integration (Python)       | Convert `.ork` files to RocketPy-compatible formats                                 |
| [SpaceTeam/ortools](https://github.com/SpaceTeam/ortools)                               | Integration Tools (Python) | Scripts like 6DOF landing scatter visualization                                     |
| [schrum2/OpenRocketQD](https://github.com/schrum2/OpenRocketQD)                         | Optimization tool (Python) | Quality Diversity optimization for rocket designs                                   |
| [waterloo-rocketry/or-monte-carlo](https://github.com/waterloo-rocketry/or-monte-carlo) | Simulation tool (Java)     | Monte Carlo simulation wrapper for OpenRocket                                       |

### Engine & Aerodynamics Extensions
| Project                                                              | Type                     | Description                            |
|----------------------------------------------------------------------|--------------------------|----------------------------------------|
| [SpaceTeam/ORLEG](https://github.com/SpaceTeam/ORLEG)                | Engine modeling (Python) | Liquid-engine generator for OpenRocket |
| [WPI-HPRC/ORBrake](https://github.com/WPI-HPRC/ORBrake) *(archived)* | Plugin (Java)            | Active drag control (air-brakes)       |

### Wind & Atmospheric Data
| Project                                    | Type                     | Description                                                                          |
|--------------------------------------------|--------------------------|--------------------------------------------------------------------------------------|
| [ORWind](https://gpsdriftcast.com/orwind/) | Atmospheric data utility | Fetches/imports multi-level wind data for OpenRocket                                 |
| [Aloft](https://aloft.onrender.com/)       | Weather data utility     | Retrieves weather/atmospheric profiles (winds, temp, pressure) for flight simulation |

### Design & CAD Integration
| Project                                                               | Type          | Description                                                                   |
|-----------------------------------------------------------------------|---------------|-------------------------------------------------------------------------------|
| [FreeCAD Rocket Workbench](https://github.com/davesrocketshop/Rocket) | CAD workbench | A rocket design workbench for FreeCAD that can import OpenRocket `.ork` files |

### Example Designs / Showcase
| Project                                                                           | Type            | Description             |
|-----------------------------------------------------------------------------------|-----------------|-------------------------|
| [TrinetraOne-OpenRocket](https://github.com/ChinmayBhattt/TrinetraOne-OpenRocket) | Example designs | Showcase rocket project |

---

## 💪 Contribute

Help us soar higher! Whether it's implementing features, writing documentation, or creating design examples, every contribution matters. Interested? Check out [how to get involved](https://openrocket.info/contribute.html) and the [practicalities of contributing](CONTRIBUTING.md).

### ✨ Contributors
- [Sampo Niskanen](https://github.com/plaa) - Original developer
- [Doug Pedrick](https://github.com/rodinia814) - RockSim designs, printing
- [Kevin Ruland](https://github.com/kruland2607) - Android version
- [Bill Kuker](https://github.com/bkuker) - 3D visualization
- [Richard Graham](https://github.com/rdgraham) - Geodetic computations
- Jason Blood - Freeform fin set import
- [Boris du Reau](https://github.com/bdureau) - Internationalization
- [Daniel Williams](https://github.com/teyrana) - Pod support, maintainer
- [Joe Pfeiffer](https://github.com/JoePfeiffer) - Maintainer
- [Billy Olsen](https://github.com/wolsen) - Maintainer
- [Sibo Van Gool](https://github.com/SiboVG) - RASAero file format, 3D OBJ export, dark theme, LWJGL 3D engine, maintainer
- [Neil Weinstock](https://github.com/neilweinstock) - Tester, icons, forum support
- [H. Craig Miller](https://github.com/hcraigmiller) - Tester

You can view the full list of contributors [here](https://github.com/openrocket/openrocket/graphs/contributors).

Windows code signing provided by [SignPath.io](https://about.signpath.io/).

### 🌍Translators
- Tripoli France
- Tripoli Spain
- Stefan Lobas / ERIG
- Mauro Biasutti
- Sky Dart Team / Ruslan V. Uss
- Vladimir Beran
- Polish Rocketry Society / Łukasz & Alex Kazanski
- Sibo Van Gool
- Mohamed Amin Elkebsi
- Oleksandr Hladin
- taotieren Simplified Chinese
- Yüksel Dağhan Güven

Crowdin translators:

<!-- CROWDIN-CONTRIBUTORS-START -->
<table>
  <tbody>
    <tr>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/sibo.vangool"><img alt="logo" style="width: 64px" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/13388561/medium/a0b098faad64d4bda30be68206e5a4a8_default.png" />
          <br />
          <sub><b>Sibo Van Gool</b></sub>
          <br />
          <sub><b>(sibo.vangool)</b></sub></a>
        <br />
        <sub><b>184607 words</b></sub>
        <br /><sub><b><code title="Arabic">ar</code></b>, <b><code title="Chinese Simplified">zh-CN</code></b>, <b><code title="Czech">cs</code></b>, <b><code title="Dutch">nl</code></b>, <b><code title="French">fr</code></b>, <b><code title="Italian">it</code></b>, <b><code title="Japanese">ja</code></b>, <b><code title="Polish">pl</code></b>, <b><code title="Portuguese">pt-PT</code></b>, <b><code title="Russian">ru</code></b>, <b><code title="Spanish">es-ES</code></b>, <b><code title="Turkish">tr</code></b>, <b><code title="Ukrainian">uk</code></b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/3Dmachine"><img alt="logo" style="width: 64px" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/14111187/medium/fe245408c845d689664e2daace62d768_default.png" />
          <br />
          <sub><b>3Dmachine</b></sub></a>
        <br />
        <sub><b>29030 words</b></sub>
        <br /><sub><b><code title="French">fr</code></b>, <b><code title="Spanish">es-ES</code></b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/guvendaghan01"><img alt="logo" style="width: 64px" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/17816801/medium/aea8419d4c08c5191c4a1bd5c123ccf9.jpeg" />
          <br />
          <sub><b>Yüksel Dağhan Güven</b></sub>
          <br />
          <sub><b>(guvendaghan01)</b></sub></a>
        <br />
        <sub><b>3355 words</b></sub>
        <br /><sub><b><code title="Turkish">tr</code></b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/Fabosch"><img alt="logo" style="width: 64px" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/17817441/medium/1c11aab50580e920465faba3b24fb172_default.png" />
          <br />
          <sub><b>Fabosch</b></sub></a>
        <br />
        <sub><b>1752 words</b></sub>
        <br /><sub><b><code title="Czech">cs</code></b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/bektasYagiz"><img alt="logo" style="width: 64px" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/18005247/medium/f7c4cc9c267876be3168013e2fb33311.png" />
          <br />
          <sub><b>Yağız Bektaş</b></sub>
          <br />
          <sub><b>(bektasYagiz)</b></sub></a>
        <br />
        <sub><b>981 words</b></sub>
        <br /><sub><b><code title="Turkish">tr</code></b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/guneyozsan"><img alt="logo" style="width: 64px" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/17797515/medium/f4204daa851d133bd1e5f7aae165b85c_default.png" />
          <br />
          <sub><b>guneyozsan</b></sub></a>
        <br />
        <sub><b>908 words</b></sub>
        <br /><sub><b><code title="Turkish">tr</code></b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/UncleRus"><img alt="logo" style="width: 64px" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/17954335/medium/a3012ef8dd6dc67ba339055d78166fec.jpeg" />
          <br />
          <sub><b>Ruslan V. Uss</b></sub>
          <br />
          <sub><b>(UncleRus)</b></sub></a>
        <br />
        <sub><b>159 words</b></sub>
        <br /><sub><b><code title="Russian">ru</code></b></sub>
      </td>
    </tr>
    <tr>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/hakucin"><img alt="logo" style="width: 64px" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/17681278/medium/86142d38b4b112b5280a97ac36d31726.png" />
          <br />
          <sub><b>Hello.1234a</b></sub>
          <br />
          <sub><b>(hakucin)</b></sub></a>
        <br />
        <sub><b>136 words</b></sub>
        <br /><sub><b><code title="Japanese">ja</code></b></sub>
      </td>
    </tr>
  </tbody>
</table><a href="https://crowdin.com/project/openrocket" target="_blank">Translate in Crowdin 🚀</a>
<!-- CROWDIN-CONTRIBUTORS-END -->

Want to help us translate OpenRocket into your language? Join our [Crowdin project](https://crowdin.com/project/openrocket) and contribute!

## 📜 License

OpenRocket is proudly open-source under the [GNU GPL](https://www.gnu.org/licenses/gpl-3.0.en.html) license. Feel free to use, study, and extend.

---
 
⭐ Please give us a star if you find OpenRocket useful, and spread the word! ⭐


<a href="https://www.star-history.com/?type=date&repos=openrocket%2Fopenrocket">
 <picture>
   <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/chart?repos=openrocket/openrocket&type=date&theme=dark&legend=top-left&sealed_token=Xvp0vEb6V9yLkglq3jkuXlS2HrHEZNXPciDDurMMBxf9V1CQcOyj3P_H3cC2V4AUaNfPDtM7rLnrfOQUTafyuwDf3wNDjFZZejgJqNBuF32odh7xByn8qY2XQHN8S0BhsP6mZtMIBsrjP3DcvW3mNtOIoqX0Enj2-YRNlEh468Y0TUPJSSCdBqLGW6TT" />
   <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/chart?repos=openrocket/openrocket&type=date&legend=top-left&sealed_token=Xvp0vEb6V9yLkglq3jkuXlS2HrHEZNXPciDDurMMBxf9V1CQcOyj3P_H3cC2V4AUaNfPDtM7rLnrfOQUTafyuwDf3wNDjFZZejgJqNBuF32odh7xByn8qY2XQHN8S0BhsP6mZtMIBsrjP3DcvW3mNtOIoqX0Enj2-YRNlEh468Y0TUPJSSCdBqLGW6TT" />
   <img alt="Star History Chart" src="https://api.star-history.com/chart?repos=openrocket/openrocket&type=date&legend=top-left&sealed_token=Xvp0vEb6V9yLkglq3jkuXlS2HrHEZNXPciDDurMMBxf9V1CQcOyj3P_H3cC2V4AUaNfPDtM7rLnrfOQUTafyuwDf3wNDjFZZejgJqNBuF32odh7xByn8qY2XQHN8S0BhsP6mZtMIBsrjP3DcvW3mNtOIoqX0Enj2-YRNlEh468Y0TUPJSSCdBqLGW6TT" />
 </picture>
</a>
