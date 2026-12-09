# Create Flares n Stuff

A NeoForge 1.21.1 addon for [Create](https://modrinth.com/mod/create) that adds a **Flare**: a block that burns off excess liquid fuel with a flame like an oil-rig flare stack.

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

## Requirements

- Minecraft 1.21.1
- NeoForge 21.1.219 or newer
- Create 6.0.10 or newer

## Building

```
./gradlew build
```

Gradle 9 needs a JDK 21 to run. The built jar ends up in `build/libs/`.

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
| `textures/particle/smoke/big_smoke_{2,4,5,6,7,8,9}.png` | smoke particle textures | unchanged; unused frames were removed |

These adapted assets stay under CC BY-NC-SA 4.0. Lang files and all other non-code material created for this mod are also released under CC BY-NC-SA 4.0.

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
