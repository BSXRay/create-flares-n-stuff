# Create Flares n Stuff

A NeoForge 1.21.1 addon for [Create](https://modrinth.com/mod/create) that adds a **Flare**, a block that burns off excess liquid fuel with a flame like an oil-rig flare stack, an **Exhaust** that vents carbon dioxide as smoke, and an **Air Intake** that turns shaft rotation into air.

## Features

- **Flare block.** Pipe fuel in from the front, or fill it with a bucket. A redstone signal (0–15) sets how strongly it burns.
- **Flare-stack flame:**
  - glowing orange flame about 2.5 blocks long, thick at the base and narrower at the tip
  - sways in a shared wind with gusts
  - a flare lying on its side bends its flame up toward the sky
  - sparks and dark, sooty smoke that rises
- **Light and sound.** A burning flare gives off light level 15 and makes fire and crackling sounds.
- **Flame damage.** Mobs and players inside the flame take damage and catch fire. Fire-resistant entities are not affected.
- **Fuels.** Lava works out of the box. Fuels from other mods are recognised when those mods are installed: TFMG, Create Diesel Generators, Create Crafts & Additions, Immersive Engineering, Mekanism, Northstar, Stellaris and others. Datapacks can add more under `data/<namespace>/flare_fuels`.
- **Goggles tooltip.** With Create's goggles you can see the status, the tank contents and the fuel burned per tick.
- **Creative tab.** The mod has its own creative inventory tab, "Create Flares n Stuff".

### Exhaust and carbon dioxide

- **Carbon dioxide.** A gas that only exists in tanks and pipes. It cannot be placed in the world. A carbon dioxide bucket can fill tanks, for example a creative fluid tank.
- **Exhaust block.** An open pipe end that points away from the face you place it on. It takes carbon dioxide from Create pipes on any side and vents everything it receives, with no limit.
- **Exhaust smoke.** Dark, puffing smoke that scales with the flow: a thin wisp at 1 mB/t, a thick plume at hundreds of mB/t, and it keeps growing beyond that.
- **Exhaust tooltip.** With goggles you see the status and the current output in mB/t.

### Air Intake and air

- **Air.** A gas like carbon dioxide: only in tanks and pipes, with a bucket for filling tanks.
- **Air Intake.** A kinetic block: connect a shaft to the back and it fills its tank with air. Pipes can pull the air from any side.
- **Output by size and speed.** Output scales linearly with RPM. 2×2 and 3×3 intakes facing the same way merge into one big intake with a larger fan and a shared tank, and produce more air per block.
- **Wrench.** Rotate it like other Create blocks; wrenching the back face disconnects or reconnects the shaft.
- **Goggles tooltip** shows this intake's output, how much is drawn from it, and the stored air. It also follows the pipes (through pumps, valves and other intakes) and shows the whole network: how many intakes and engines are connected, their total output, how much air the engines need and how much is actually drawn, with a warning if there is not enough air or the pumps/pipes are too slow.

### Industrial Pump

- **A Mechanical Pump that runs faster inside.** Works exactly like Create's Mechanical Pump (driven by cogs or shafts, pushes in the facing direction), but it moves fluid as if it turned at 10 × its input RPM. The kinetic network still sees the real RPM. One Industrial Pump moves as much fluid as 10 Mechanical Pumps, which saves space with a strong motor.
- **Stress.** It uses 40 SU per RPM, the same as 10 Mechanical Pumps.
- **Goggles tooltip** shows the internal speed and the current flow in mB/t.
- Both values are configurable.

### Create Diesel Generators integration (optional)

If [Create: Diesel Generators](https://modrinth.com/mod/create-diesel-generators) is installed:

- **Huge Diesel Engines produce carbon dioxide** while running, between an idle rate and a full-load rate depending on how much of the network's stress capacity (SU) is used.
- **Every side except the shaft side takes pipes.** Fuel goes in; pumps pulling from the engine only get carbon dioxide, never fuel.
- **Full storage stops the engine.** When its carbon dioxide storage is full, the engine stops like an engine without fuel and starts again below 90 %.
- **Engines need air** (can be turned off). Air is piped in through the same sides as fuel. Without air the engine keeps running on a 30-second reserve, then stops and starts again once it has air for about a second. The reserve is full again as soon as the engine's air tank is at least 45 % full (configurable). Under stress load it uses a little more air.
- **Engines next to each other share everything.** Huge Diesel Engines that touch form a group. Fuel, air and carbon dioxide pipes can go on any engine of the group and serve all of them; fluids are spread evenly. Redstone works the same way: a lever on any engine turns off the whole group, and with CDG's analog speed control the strongest signal anywhere on the group sets the speed of all engines.
- **Goggles tooltip** shows the group size, stored air and carbon dioxide, the air reserve, the current air consumption and carbon dioxide output in mB/t, and a warning when the engine has stopped.

## Configuration

`config/create_flares_n_stuff-common.toml`:

| Setting | Default | Meaning |
|---|---|---|
| `fuelMbPerTickAtFullPower` | `10.0` | mB burned per tick at redstone 15 |
| `fuelTankCapacityMb` | `1000` | internal tank size |
| `flameDamageEnabled` | `true` | whether the flame hurts entities |
| `flameDamage` | `4.0` | damage (half hearts) every 10 ticks at full power |
| `flameFireSeconds` | `4` | how long entities keep burning |
| `fuels.*.burnRate` | per fuel | percentage of `fuelMbPerTickAtFullPower` |
| `additionalFlareFuelLines` | empty | extra fuels, e.g. `mod:fuel=100;mod:other=150` |

Changes to burn rates and damage take effect immediately. Newly added fuels need `/reload`.

Air Intake (`[airIntake]`):

| Setting | Default | Meaning |
|---|---|---|
| `smallMbPerTickAt256Rpm` | `40.0` | air of a 1×1 intake at 256 RPM (linear with RPM) |
| `mediumMbPerTickAt256Rpm` | `200.0` | air of a 2×2 intake at 256 RPM |
| `largeMbPerTickAt256Rpm` | `540.0` | air of a 3×3 intake at 256 RPM |
| `tankCapacityMb` | `1000` | tank of a 1×1 intake; 2×2 holds 4×, 3×3 holds 9× |

Industrial Pump (`[industrialPump]`):

| Setting | Default | Meaning |
|---|---|---|
| `rpmMultiplier` | `10.0` | the pump moves fluid at input RPM × this value (flow per tick = RPM / 2) |
| `stressImpact` | `40.0` | stress impact in SU per RPM (Mechanical Pump: 4) |

Create Diesel Generators integration (`[createDieselGenerators]`):

| Setting | Default | Meaning |
|---|---|---|
| `dieselEnginesProduceCarbonDioxide` | `true` | Huge Diesel Engines produce carbon dioxide; if off, they behave like normal CDG engines |
| `carbonDioxideIdleMbPerTick` | `2.0` | mB/t at 0 % stress load |
| `carbonDioxideFullLoadMbPerTick` | `20.0` | mB/t at 100 % stress load (linear in between) |
| `carbonDioxideTankCapacityMb` | `1000` | carbon dioxide an engine can store before it stops |
| `dieselEnginesRequireAir` | `true` | Huge Diesel Engines need air to run |
| `airIdleMbPerTick` | `20.0` | air used per tick at 0 % stress load |
| `airFullLoadMbPerTick` | `25.0` | air used per tick at 100 % stress load (linear in between) |
| `airTankCapacityMb` | `1000` | air an engine can store |
| `airReserveSeconds` | `30` | seconds an engine keeps running without air (0 = stop at once) |
| `airReserveResetPercent` | `45` | how full the air tank must be to refill the reserve |

## Requirements

- Minecraft 1.21.1
- NeoForge 21.1.219 or newer
- Create 6.0.10 or newer
- Optional: Create: Diesel Generators 1.21.1-1.3 or newer

## Building

```
./gradlew build
```

GitHub Actions builds every push; the jar is attached to the run. Pushing a `v*` tag also creates a GitHub release with the jar.

Gradle 9 needs a JDK 21 to run. The built jar ends up in `build/libs/`.
Create Diesel Generators is downloaded from the Modrinth Maven for compiling and the dev client; it is not bundled in the jar.

## License and attribution

This mod is an **unofficial derivative** of
[Create Propulsion: Simulated](https://github.com/Propulsion-Team/create-propulsion-simulated)
by Sergey Feduk, Tronco_78, Bunting_chj, SSnowly, KyivSec and contributors.
It is not an official release of that project.

### Source code: GPL-3.0-or-later

All source code is licensed under the GNU General Public License v3.0 or later. Parts of it are ported from Create Propulsion: Simulated:

- the fuel tank and burn logic
- the fuel table and datapack format
- the plume particles and particle collision
- the plume trail math

See [LICENSES/GPL-3.0-or-later.txt](LICENSES/GPL-3.0-or-later.txt).

### Air Intake code: MIT NON-AI (TFMG)

The files in `src/main/java/com/createflaresnstuff/intake/` are based on the Air Intake from
[Create: The Factory Must Grow](https://github.com/Drmangotea/Create-The_Factory_Must_Grow) by DrMangoTea,
licensed under the MIT NON-AI License (see [LICENSES/MIT-NON-AI-TFMG.txt](LICENSES/MIT-NON-AI-TFMG.txt)).
Changes: own air tank and config-driven output, goggle stats, no TFMG registries or fluids.
No TFMG assets are used; the Air Intake models and textures were made for this mod.

### Assets (models and textures): CC BY-NC-SA 4.0

The following assets come from Create Propulsion: Simulated. They are licensed under
[Creative Commons Attribution-NonCommercial-ShareAlike 4.0](LICENSES/CC-BY-NC-SA-4.0.txt),
with the additional distribution permission described in
[LICENSE-create-propulsion-simulated.md](LICENSE-create-propulsion-simulated.md):

| Asset in this mod | Original asset | Changes made |
|---|---|---|
| `models/block/flare.json` | thruster block model | renamed; texture references point to this mod; the particle texture now uses the flare texture |
| `textures/block/flare.png` | thruster texture | renamed only, otherwise unchanged |
| `textures/particle/plume/plume5.png`, `plume6.png` (+ `_grayscale`) | plume particle textures | unchanged; the unused frames 1–4 were removed |
| `textures/particle/smoke/big_smoke_{2,4,5,6,7,8,9}.png` | smoke particle textures | unchanged; unused frames were removed; also used for the exhaust smoke (`particles/exhaust_smoke.json`), tinted dark gray in code |

These adapted assets stay under CC BY-NC-SA 4.0. Lang files and all other non-code material created for this mod are also released under CC BY-NC-SA 4.0. Created for this mod:

- the Exhaust block model and texture (`models/block/exhaust.json`, `textures/block/exhaust.png`)
- the carbon dioxide and air fluid textures (`textures/fluid/carbon_dioxide.png`, `textures/fluid/air.png`), generated procedurally
- the Air Intake models and textures (`models/block/air_intake/`, `textures/block/air_intake/`)
- the Industrial Pump models and texture (`models/block/industrial_pump/`, `textures/block/industrial_pump.png`)

### Changes compared to the original (code)

- Reduced to a single 1×1×1 block, now called "Flare" (formerly "thruster").
- Removed:
  - all thrust, physics and Sable integration
  - multiblock, oxidizer and ComputerCraft support
  - obstruction checks
- Added:
  - bucket filling
  - the flare-stack flame look (size, colours, wind, sway, buoyancy, sparks, sooty smoke, glow)
  - block light and sounds
  - flame damage
  - live config reload for burn rates
  - its own creative tab
  - the Exhaust block, the carbon dioxide fluid and the exhaust smoke particle
  - the Air Intake block and the air fluid
  - the Industrial Pump (a subclass of Create's Mechanical Pump, plus two small mixins that make Create's pump logic use its internal speed)
  - the optional Create Diesel Generators integration (a small mixin on the Huge Diesel Engine and a read-only accessor on Create's kinetic block entity), including carbon dioxide output and air consumption
