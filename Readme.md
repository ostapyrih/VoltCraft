<div align="center">

<img src="src/main/resources/assets/voltcraft/icon.png" width="128" alt="">

# VoltCraft

**Real electricity for Minecraft: volts, amps, heat and chemistry instead of energy units**

![Minecraft 1.21.1](https://img.shields.io/badge/Minecraft-1.21.1-62b47a)
![NeoForge 21.1](https://img.shields.io/badge/NeoForge-21.1.268%2B-d7742f)
![Java 21](https://img.shields.io/badge/Java-21-5382a1)
![License MIT](https://img.shields.io/badge/License-MIT-blue)

[**Player guide**](https://ostapyrih.github.io/VoltCraft/) · [Download](https://github.com/ostapyrih/VoltCraft/releases) · [API](docs/api.md) · [Plan](wiki/implementation-plan.md) · [Design notes](wiki/index.md)

<img src="docs/images/house.png" width="900" alt="A room wired from a battery and an inverter through a panel, a switch and sockets">

</div>

VoltCraft calculates every circuit by Ohm's and Kirchhoff's laws, twenty times a second. A thin cable drops voltage and
heats up, an overloaded one burns, a full battery stops taking current, and nothing flows without a return wire.

> [!WARNING]
> Early development. Blocks, recipes and figures still change between versions, so back up your world.

| | |
|---|---|
| ![A solar panel charges a battery through a controller](docs/images/solar.png) | ![A wall socket, an extension lead and two benches on cords](docs/images/cords.png) |
| The multimeter on a charge controller: 40.72 V from the panel, 12.56 V into the battery | Plugs, sockets and an extension lead |
| ![Generators, a hand dynamo and solar panels, flat and leaning](docs/images/sources.png) | ![A cell rack and five kinds of battery blocks](docs/images/batteries.png) |
| Generators, a hand dynamo and solar panels | The bench, a rack of 18650 cells, NiMH, NiCd, LTO, LiFePO₄ and lead-acid |
| ![A battery charger, a solar controller and four inverters](docs/images/converters.png) | ![Knife switches, fuses and breakers](docs/images/switchgear.png) |
| A battery charger, a solar controller and four inverters | Knife switches, an empty, a blown and a good fuse, a tripped and a closed breaker |
| ![Power stations, one of them on a folding panel](docs/images/stations.png) | ![Adapters for 9 to 24 V in wall sockets](docs/images/adapters.png) |
| Power stations of 3600, 1024 and 256 Wh | Adapters for 9 to 24 V, all on one kind of cord |
| ![Four types of plugs in their sockets](docs/images/plugs.png) | ![Folding panels charge cells and a power bank over USB](docs/images/portable.png) |
| Plugs, from the right: flat 2.5 A, common 16 A, three-phase 16 A, an empty 32 A socket, 32 A | Folding panels charge cells and a power bank over USB |
| ![A generator earthed with a ground rod](docs/images/earth.png) | ![Three phases on the oscilloscope](docs/images/oscilloscope.png) |
| A generator earthed with a ground rod | Three phases on the oscilloscope |
| ![A wire led up the stairs](docs/images/stairs.png) | ![Warm wires in the thermal camera](docs/images/thermal.png) |
| Wires follow stairs; the outline shows the next piece | Wires at 27 A through the thermal camera |

The figures in these pictures come from the running simulation.

## What works

- **Wires** of 2.5, 16 and 50 mm² copper, a mains and a low-voltage cable, each with its amps in the tooltip, real resistance, heating and melting. Electric fence and heating wire besides. Thin insulated wires run along walls, up to six on one face; the colour is up to you, and sizes can be mixed.
- **House wiring:** mains cable, junction boxes, wall glands, sockets for indoors and outdoors, an energy meter, crafted cords and extension leads. Four types of cord from a flat 2.5 A one to a red three-phase 32 A one, each with its own socket. Inverters and generators have sockets of their own.
- **House panel** for 6 or 12 modules: breakers B6 to C40, residual-current modules and a voltage relay that guards the house below 180 V and above 250 V.
- **Switches** for one lamp from two or three places, a dimmer and a timer.
- **Switchgear:** busbar, junction box, knife switch, contactor, circuit breaker, residual-current breaker, fuse box. You see from outside whether one is open, tripped or blown.
- **Batteries:** LiFePO₄, lead-acid, LTO, NiMH and NiCd blocks, a rack for 18650 cells, loose AA, AAA, 18650, 21700 and coin cells, and chargers for them: a 230 V one for the blocks and a small USB one for loose cells. Each chemistry has its own voltage curve, wear and temperature limits.
- **Generation:** four kinds of solar panels that can be tilted and shade each other, an MPPT charge controller, a hand crank, a portable and a three-phase fuel generator.
- **Low voltage:** USB and USB-C adapters and six more for 9 to 24 V that sit in a socket, USB sockets for the wall, and a thin two-core cable.
- **Portable power:** folding solar panels of 25, 50 and 100 W, power banks, and power stations of 256, 1024 and 3600 Wh with sockets, USB and 12 V.
- **Conversion:** a DC converter that lowers and raises, a transformer that works both ways, rectifiers, and inverters from a cheap stepped one to a hybrid that charges its battery from the generator. The waveform matters: behind a modified sine a rectifier gives less voltage and a transformer runs hotter.
- **Safety:** short circuits trip or burn what is not protected, bare live wires shock, also through water. Gloves and a residual-current breaker protect you.
- **Earthing:** ground rods, earth wires and the soil are part of the circuit. A live wire on an earthed case trips the breaker, and a supply without earth floats, as in real life.
- **Multimeter** on two AA cells. It shows volts, amps and watts, and says why a circuit does not work.
- **Instruments and tools:** a clamp meter that remembers the highest current, an oscilloscope, a thermal camera, pliers to cut and join wires, fuse cartridges from 10 to 64 A, and a bench that tests cells and charges them inside a tool.
- **Materials:** six ores and the whole way from quartz to solar cells and transistors.
- **Energy Bridges** from 230 V to FE for machines of other mods, and from their FE back to 230 V.

VoltCraft makes, stores, carries and measures electricity. Lamps, furnaces and computers come from other mods through its [API](docs/api.md).

## State

Household electricity from the [plan](wiki/implementation-plan.md), the modular panel and small 5–24 V supplies are done. Every device has the shape of a real one. Next come household wind and water power and an industrial grid with 10 kV lines and power stations. Not simulated yet:

- reactive power of motors and long cables
- fires from overheated cables
- shocks from terminals, busbars and loose wire ends
- insulation that wears out; so far only water breaks it down

## Install

1. Install [NeoForge](https://neoforged.net/) 21.1.268 or a newer 21.1.x for Minecraft 1.21.1.
2. Put the VoltCraft jar into `mods`. A server and every player on it need the mod.

## First circuit

The [player guide](https://ostapyrih.github.io/VoltCraft/) (also [in Ukrainian](https://ostapyrih.github.io/VoltCraft/uk/)) shows where every wire goes, with ready circuits, all recipes and what each multimeter message means.

1. Place a solar panel, an MPPT charge controller and a battery block.
2. Set the controller to the voltage of the battery. It starts at 24 V; a LiFePO₄ block needs 48 V.
3. Run two wires between each pair, plus to plus and minus to minus: click a terminal, lead the wire along the floor click by click, click the other terminal. Hold a cable or the multimeter and look at a block to see its terminals.
4. For 230 V, drive a ground rod at least 3 blocks into soil and lead a yellow-green wire from it to the generator or inverter.
5. Right-click a cable or a device with the multimeter to see what flows, or what is missing.

| Action | How |
|---|---|
| Change the colour of a wire | Shift + right-click in the air |
| Go on with a wire | right-click its loose end, then the floor or wall |
| Plug a device in | craft a cord, hold it, right-click the device, then a socket |
| Pull the cord out | right-click the socket with an empty hand |
| Start a fuel generator | add fuel, then right-click with an empty hand until it catches; it takes a few pulls |
| Stop it | sneak and right-click with an empty hand |
| Branch a wire | click the wire, or a terminal that already has one; a mains cable needs a junction box |
| Cut or join the end of a wire | right-click it with the pliers |
| Drive a ground rod deeper | right-click it with another rod |
| Put cells into the multimeter or another instrument | Shift + right-click; they need cells in creative mode too |
| Try things without a panel | Creative Generator and Creative Load |

## For mod authors

Describe a device in volts and watts; VoltCraft does the wiring and the mathematics:

```java
@Override
protected void describe(ElectricalDevice.Builder device) {
    device.input(InputSpec.constantPower(230, () -> on ? 100 : 0).ac().range(180, 260));
}
```

The [guide](docs/api.md) covers consumers, generators, measuring, battery-powered tools, phones with built-in batteries, and VoltCraft as an optional dependency.

## Build

Needs Java 21.

```
./gradlew build                # both jars in build/libs: the mod and its API
./gradlew test                 # physics tests
./gradlew runGameTestServer    # circuits tested in the game
./gradlew runClient            # start the game with the mod
python site/build.py           # the player guide, into build/site
./gradlew runData              # regenerate models, recipes and language files
```

| Folder | What is in it |
|---|---|
| [`src/api`](src/api/java/com/ostapyrih/voltcraft/api) | public API, compiled without the rest of the mod |
| [`src/main`](src/main/java/com/ostapyrih/voltcraft) | blocks, items, screens and the simulation ([how it solves](docs/kernel.md)) |
| [`src/example`](src/example/java/com/example/appliances) | example mod that uses only the API |
| [`src/gametest`](src/gametest/java/com/ostapyrih/voltcraft/gametest) | tests that run in the game |
| [`wiki`](wiki/index.md) | physics, figures with their sources, and the plan |

Ideas, bug reports and pull requests are welcome in [issues](https://github.com/ostapyrih/VoltCraft/issues). New physics needs a test and a source for its figures.

## License

[MIT](LICENSE.txt)
