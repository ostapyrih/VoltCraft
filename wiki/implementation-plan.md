# VoltCraft Implementation Plan & Roadmap

This page is the single source of truth for project status. Other pages (`core-idea.md`, category pages, `Readme.md`) link here instead of restating it. Dated history lives in [[log|Activity Log]].

## Rules of this plan

1. **Every component has the job it has in real life.** If a component seems pointless in the game, the simulation is missing the effect it exists for. Add the effect; do not delete the component (decided 2026-12-24).
2. **A phase is done when its "Done when" list passes** in unit tests or GameTests, and the phase has been played once in the client.
3. **Physics is real, time is not.** Volts, amps and watts are real units. Storage, fuel and cycle wear run 24 times faster than the clock (`STORAGE_TIME_SCALE`): an hour of play is a day of use. It was 72, one Minecraft day for one real day, but batteries then emptied in minutes (changed 2026-12-24). The sun and self-discharge follow the Minecraft day.
4. **Figures come from real devices or are computed from physics** (decided 2026-12-24). Those marked *proposed* are not settled and need the user's approval before the phase starts.
5. **VoltCraft makes, stores, converts, carries, protects and measures electricity. It does not use it up** (decided 2026-12-24). Lamps, furnaces, motors and other consumers are separate mods built on `com.ostapyrih.voltcraft.api`. Here they exist only as test devices. Ideas for the first such mod: [[ideas/consumer-mod|consumer mod]].

## Roadmap at a glance

| Phase | Scope | Missing effect it adds | Status |
| --- | --- | --- | --- |
| 1–6 | Materials, cables, storage, kernel, conversion, solar, Energy Bridge | — | ✅ Done |
| 6.5–6.8 | Protection, NeoForge 1.21.1 port, physics correction, foundations | — | ✅ Done in code, client play-test open |
| 7 | Multimeter | Seeing volts and amps | ✅ Done |
| 8 | Performance of large grids | — | ✅ Done with 6.8 |
| 9 | API for consumer mods | Other mods can use the power | ✅ Done |
| 10 | Cells in time and cold | Self-discharge, temperature | ✅ Done |
| 11 | A real AC grid | Synchronisation, inrush current | ✅ Done |
| 11b | Three-phase supply | Three wires instead of six | ✅ Done |
| 12 | Power quality | Ripple | ✅ Done |
| 12b | House wiring: thin wires, mains cable, sockets, panel, plugs | — | ✅ Done |
| 14 | Shock protection, water, remaining instruments, tools, bench | Live wires in water, gloves, residual-current breaker | ✅ Done |
| 15 | E1: power adapters, USB, thin low-voltage cable | 5–24 V without a converter block | Done 2026-12-31, released in 0.11 |
| 15b | E1b: power banks, portable stations, folding panels | Power that is carried | Done 2026-12-31, released in 0.11 |
| 14b | New look: real shape, size and connection for every older device | — | Done 2026-12-31: sources in 0.11, the rest in 0.12 |
| 16 | H1: modular panel, voltage relay, switching comfort | Protection against wrong voltage | Done 2027-01-01, not released |
| 16b | H1b: household sources | Power without coal and without a field of panels | Planned |
| 17 | G0: foundations of a large grid | Distance, shared frequency, reactive power | Planned |
| 18 | G1: 400 V industry, first two stations (water, steam) | More than 22 kW | Planned |
| 19 | G2: 10 kV lines and substations | Losses over distance | Planned |
| 20 | G3: wind, sun, 500 kW, grid battery | A mix of sources | Planned |
| 21 | E2: 24 V control wiring | Automation without redstone | Planned |
| 22 | H2: backup supply, both-way meter | Failure of the grid | Planned |
| 23 | G4: running a grid | Shortage and black start | Planned |
| — | Ideas, not committed: insulation fire, flow batteries, graphite blocks | — | — |

Phase 13 (corrosion) was dropped on 2026-12-24: slow upkeep without a decision for the player, and insulated wires would not corrode anyway. Its water moved to phase 14.

## Next: three branches

Written 2026-12-31. Phases 1–14 made one house work: 230 V, a few kilowatts, some tens of blocks. From here the mod grows
in three directions that differ in voltage, power and distance. They share one solver and one API, and each phase is
useful without the ones after it.

| Branch | Voltage | Power | Distance | What it gives the player |
| --- | --- | --- | --- | --- |
| **H — Household** | 230 V, 400 V | up to 20 kW | one house | A house that protects itself and switches over by itself |
| **G — Industrial grid** | 400 V, 10 kV | 20 kW to 1 MW | up to some km | Power stations, lines and substations for a whole server |
| **E — Small electronics** | 5, 12, 24 V DC | up to 100 W | up to 30 m | Adapters, USB and control wiring for small devices |

New figures below are *proposed* (rule 4) unless a source or a calculation stands beside them.

### Portions: small first, foundation first

Set by the user on 2026-12-31. Each portion stands on the one before it, is played once and can be released alone.
Everything new comes with its own model and real connection from the start.

| Portion | What is made | Why at this place | Phase |
| --- | --- | --- | --- |
| **1. Foundation of 5 V** | USB adapter that sits in a socket, USB cable, USB plug in the API; the cell charger as a small tray on USB. **Done in code 2026-12-31, released in 0.11** | Every small device needs these; the charger proves them | 15 |
| **2. The rest of low voltage** | Adapters 12 and 24 V, USB socket for the wall, car adapter, thin two-core cable, USB-C with a choice of voltage. **Done in code 2026-12-31, released in 0.11** | Same parts as portion 1 with other voltages | 15 |
| **3. Power in the pocket** | Folding panels 25, 50 and 100 W, two power banks. **Done in code 2026-12-31, released in 0.11** | Sources and stores for the same USB cable | 15b |
| **4. Power stations** | 256, 1024 and 3600 Wh. **Done in code 2026-12-31, released in 0.11** | Joins sockets, USB, 12 V and panels of portions 1–3 in one block | 15b |
| **5–8. New look** | Sources (released in 0.11, with shade between panels), batteries, conversion, switchgear (released in 0.12). **Done in code 2026-12-31** | Older devices already work, only their shape is missing | 14b |
| then | Panel of modules, household sources, large grid | Kilowatts after watts | 16 on |

### Order

| Phase | Branch | Scope | Needs |
| --- | --- | --- | --- |
| 15 | E1 | Power adapters, USB, thin low-voltage cable | — |
| 15b | E1b | Portable power: power banks, stations, folding panels | 15 |
| 14b | all | A shape for every older device block | — |
| 16 | H1 | A panel built from modules, voltage relay, switching comfort | — |
| 16b | H1b | Household sources: small wind, stream, balcony solar, standby generator | — |
| 17 | G0 | Foundations of the grid: two-way transformer, long lines, unloaded chunks, common frequency, speed | — |
| 18 | G1 | 400 V industry, with the water and steam station of 30 and 100 kW | 16b, 17 |
| 19 | G2 | 10 kV lines and substations | 17, 18 |
| 20 | G3 | The other stations | 18, 19 |
| 21 | E2 | Control wiring, 24 V | 15 |
| 22 | H2 | Backup supply and selling back | 16; three-phase part 18 |
| 23 | G4 | Running a grid | 19, 20 |

Small things first: phases 15 and 16 need nothing new from the solver, and TactCraft can use 15 at once. Phase 17 adds
hardly a block and is the largest risk, so no block of G is drawn before it passes.

### Two families of sources

| | Household (Phase 16b) | Industrial (Phase 20) |
| --- | --- | --- |
| Building it | One block, ready to use | A drive and a generator joined by a shaft |
| Output | 230 V, or DC into a battery | 400 V three-phase, through a transformer to 10 kV |
| Power | 0.3 to 3 kW, 6 kW for a workshop | 30 to 500 kW |
| Joined to others | Through the battery and the inverter | On one line, sharing load by frequency (Phase 17) |

A house must never need a shaft, and a power station must never be ten portable generators in a row.

### Where the loads live

Rule 5 stays: a kettle, a lamp or a machine is a load and belongs to a mod built on the API. For each branch VoltCraft
adds what the loads plug into, and the API what they need to describe themselves. The household loads with their figures
are in [[ideas/consumer-mod|consumer mod]].

---

## Phase 14b: Devices that look like devices

**What is missing:** 36 device blocks are plain cubes with a picture on each side: every generator, battery, converter,
inverter, rectifier, transformer, breaker and switch. Only the things of a house wall (sockets, panel, meter) have a shape. A generator can
be told from an inverter by its colour only (seen by the user 2026-12-31).

**Status:** pack 1 ✅ built 2026-12-31 (released in 0.11; the frame rate with 100 running devices is not measured yet); packs 2, 3 and 4 ✅ built 2026-12-31 (released in 0.12). Inverters and controllers stand on the floor: their battery screws are behind, where a wall would be.

**Rules**
* One block is one metre: a device is as large as the real one, not as large as its block. What would be smaller than about half a block is enlarged until it can be recognised and clicked, as the sockets are.
* It is recognised by its outline from ten blocks away, without its colour.
* The screws stay where they are, so no circuit has to be rebuilt. A smaller body gets a short lead or a terminal strip out to the screw.
* What moves in life moves here: fan, flywheel, pull cord, crank, lever, lamp, needle. Only while the device runs.
* Models are plain boxes, at most about 40 each, no ticking. **Every** new block and item of the later phases gets its own model by the same rules; none is released as a cube.
* Not only the shape: supply and way of connecting are those of the real device too. What has a cord in life has a cord here.

| Pack | Blocks | New look |
| --- | --- | --- |
| **1. Sources** | `generator_portable_inverter` | A small suitcase set, 0.5 × 0.3 × 0.45 m: handle on top, pull cord at the side, two sockets, exhaust; the flywheel turns |
| | `generator_three_phase` | Open tube frame on two wheels, tank on top, engine and alternator seen inside |
| | `generator_hand_crank` | A box on a stand with a crank that turns |
| | four solar panels | 4 cm thin on a frame, tilted towards the sun by the player: flat, 22.5° or 45° (block models turn in these steps); the concentrator has lenses |
| **2. Batteries** | `battery_block_lead_acid` | Low black box with six caps and two lead posts |
| | `battery_block_lifepo4`, `battery_block_lto` | Metal rack module with handles and a row of charge lamps |
| | `battery_block_nicd`, `battery_block_nimh` | Row of separate cells in a steel tray |
| | `battery_rack_modular`, `battery_bench` | Cells are seen in their places; the bench stays as large as a table |
| **3. Conversion** | five inverters | Flat case with cooling fins, screen and fan; stands on the floor |
| | `charge_controller_mppt`, `battery_charger_mains` | Small wall case with fins and a screen |
| | four DC converters | Small finned brick on a mounting plate |
| | three rectifiers, two transformers | Diodes on a heat sink; iron core with two copper coils |
| | `capacitor_bank`, two energy bridges | Row of tall cans; case with a coil in the middle |
| **4. Switchgear** | `circuit_breaker`, `residual_current_breaker`, `fuse_box` | Small box on the wall or floor with a lever or a cartridge behind glass |
| | `knife_switch`, `contactor_relay`, `copper_busbar` | Open copper blades that move; contactor on a rail; bar on insulators |

**The cell charger** was the worst of all, a block of one metre that wants 12 V on screws. It moved to portion 1, see Phase 15.

**Sizes to aim at** (usual ones, width × depth × height in cm; each to be checked against a data sheet before its model):

| Device | Real size | Connection |
| --- | --- | --- |
| Lead-acid, 120 Ah | 41 × 18 × 24 | two posts |
| LiFePO₄ module, 4.8 kWh | 48 × 45 × 14 | two terminals in front; stacks |
| Inverter, 3 to 8 kW | 45 × 20 × 55 on a wall | screws for the battery, sockets or L and N |
| Solar controller, 60 A | 25 × 10 × 30 on a wall | screws |
| Battery block charger, 1500 W | 30 × 12 × 20 | cord and two clamps |
| Buck, boost converter | 25 × 15 × 7 | screws |
| Linear regulator, bridge rectifier | 10 × 8 × 5 on a heat sink | screws |
| Transformer, 5 kVA | 25 × 20 × 25 | screws |
| Breaker, fuse, contactor | 2 to 7 × 7 × 9 on a rail | screws |

A device this small still takes its whole block, but it sits on the floor, a wall or another block, and one can walk past it.

* **Order:** after the small things (portions 1–5); pack 1 first, then 2, 3, 4. Each is a release of its own.
* **Who:** models and movement in code, textures by the artist from `docs/assets.md`, because every model needs a new layout of its texture.
* Bare cables stay full blocks for now: their size is what joins them to every neighbour.

**Done when**
* no device of the pack is a full cube, and each is named rightly from its outline on a grey picture;
* every circuit test passes without a change of the terminals;
* a world with old devices opens and every wire still ends at a screw;
* 100 running devices in sight cost no more than 5% of the frame rate.

## Phase 15 (E1): Power adapters and USB

**Missing effect:** 5 V and 12 V exist only behind a full-size converter block that has to be wired and set.

**Status:** done in code 2026-12-31. The car adapter is a wall socket for a battery (`socket_usb_dc`); a DC terminal was added, so that an adapter can feed the thin cable. Details: [[conductors/house-wiring|House Wiring]].

| Block or item | Job in real life | Figures |
| --- | --- | --- |
| Wall adapter 5 V | Charges phones, runs small devices | 230 V in, 5 V 2 A, 10 W; sits in a socket |
| Wall adapter 12 V, 24 V | Routers, LED strips, small tools | 24 W each |
| USB-C charger | Laptops and fast charging | 5, 9, 15 or 20 V, at most 5 A, 100 W; the device asks for the voltage |
| USB socket for the wall | Charging without an adapter | 230 V in, two ports, 5 V 3 A together; takes the wires of a socket |
| Car adapter | USB from a 12 V or 24 V battery without an inverter | 9–32 V in, 5 V 3 A |
| Two-core cable 2 × 0.5 mm² | Bells, LED strips, sensors | 0.034 Ω per block and core, 3 A |

**The cell charger** is the first device on USB. Real four-bay chargers measure
[14 × 10 × 4 cm](https://www.bhphotovideo.com/c/product/1059972-REG/nitecore_d4_4_slots_digital_charger.html) and newer ones
[take USB](https://www.nitecore.com/product/ums4).

* A flat tray on the floor or a table with four bays, the cells in them visible, and a lamp per bay: red charges, green full.
* **5 V by a USB cable** from the adapter, not a mains cord of its own (decided by the user 2026-12-31). The screws are gone.
* 2 A for one cell at most. The bays share the watts of the adapter, not its amps: about 0.5 A each for four 18650, 1.25 A (half the capacity per hour) for four AA NiMH.

* An adapter draws a little with nothing connected (at most 0.1 W, the EU limit for this size) and leaves ripple: 1–2% for a good one.
* **Why 24 V exists**, calculated for 24 W over 10 blocks of 2 × 0.5 mm²: at 12 V the drop is 1.36 V (11%), at 24 V 0.68 V (3%).
  10 W at 5 V would lose 27%, so USB cables stay short.
* **API:** a low-voltage plug beside `plug()`: the device names a voltage or a list (USB-C), and which cable fits.

**Done when**
* a device of the example mod charges from a wall adapter, a USB socket and a car adapter, and refuses a plug of another voltage;
* the drops above hold within 5%;
* overload switches the adapter off, it does not burn;
* a USB-C device gets 20 V from a USB-C charger and 5 V from a simple one.

## Phase 15b (E1b): Portable power

**Status: ✅ built 2026-12-31**, textures by the artist still to come.

**Missing effect:** all power is built in place. For a camp, a mine or the first night there is only the generator with its noise and coal.

| Item or block | Job in real life | Figures |
| --- | --- | --- |
| Power bank, small and large | Phone and tools on the way | *Proposed:* 37 Wh and 74 Wh, USB-A 10 W, USB-C 20 and 65 W. Charges a 15 Wh phone 2 or 4 times. An item; works from the inventory |
| Power station, small | Camp | 256 Wh; *proposed* 300 W; sun up to 110 W at 11–30 V |
| Power station, medium | A room in an outage, tools on a site | 1024 Wh, 1800 W; sun up to 500 W at 11–60 V |
| Power station, large, on wheels | Fridge and light for a day | 3600 Wh, *proposed* 3600 W; sun up to 1600 W at 11–150 V |
| Folding solar panel, 25, 50 and 100 W | Phone, power bank or station on the way | *Proposed:* USB 5 V 2.4 A on all three; 50 and 100 W also have an 18 V lead for a station. Open 0.12, 0.23 and 0.47 m². Folded one slot; a click lays it on the ground |

(Energy, medium output and solar limits are those of real stations of these three sizes.)

* **All in one block:** battery, inverter, solar controller, charger. Sockets, USB and a 12 V car socket in front; 230 V cord, panel and car input behind. No wire has to be laid.
* **Carried as an item** with its charge inside, like a mined battery block. One in a slot; the large one slows the player down.
* **Backup:** plugged in between socket and device it passes the mains through and takes over within one tick when they fail. So a computer survives an outage before Phase 22.
* Everything small in a house (47 W) runs about 10 minutes of play on the small one, 40 on the medium, 150 on the large one: the inverter itself takes 8 W.
* **What a folding panel is good for** (sizes set by the user, 2026-12-31). The 25 W one gives about 22 W at noon: a 15 Wh phone is full in 3 to 4 minutes of play, because one USB cable carries about 12 W. The 100 W one fills the small station in 1.4 Minecraft days and the medium one in 5.7; the 50 W one takes twice as long.
* A station charges from a socket (the medium one in 2 minutes at 1200 W), from a car battery, a folding panel, or ordinary panels.
* **Why it does not replace a built system:** it costs more per kWh than a battery block, cannot feed the wires of a house, and its output is limited. The medium one will not boil a 2000 W kettle.
* Law 4 divides item cells from battery blocks. A station is a block that is carried, a power bank an item with 18650 cells inside.

**Done when**
* a player far from home charges a phone with the folding panel alone, and has light from a station without one wire;
* charge, wear and temperature survive picking up, placing and a restart;
* a computer behind a station does not restart when the mains fail;
* station to station or its own socket never gains energy.

## Phase 16 (H1): A house that protects itself

**Status:** ✅ built 2027-01-01, not released. All four points below are game tests (`ModularPanelGameTests`, `PanelModuleTest`). Textures of the modules are temporary. Details: [[conductors/house-wiring|House wiring]], section 7.

**Missing effect (until then):** the panel had fixed 32 A and 3 × 16 A; nothing guarded against wrong voltage, only against current.

| Block or item | Job in real life | Proposed figures |
| --- | --- | --- |
| Modular panel, 6 and 12 places | Every group has the breaker its wire needs | Modules are items put in by hand |
| Breaker modules | Overload and short circuit | 6, 10, 16, 25, 32, 40 A, curves B and C |
| Residual-current module | Shock | 30 mA per group, 100 mA for the whole house |
| **Voltage relay** | Cuts the house off at bad voltage, comes back by itself | off below 180 V and above 250 V, back after 60 s; both limits can be set |
| Two-way and crossover switch | One lamp from two or more places | 10 A |
| Dimmer, timer switch | Light and heaters by hand and by time | 300 W; 16 A |
| Meter socket | What one device uses | W and kWh on the plug |
| Outdoor socket and box | Outside without leaking when water is near | closed lid |

* Selectivity is the lesson: the breaker nearest the fault opens, the others stay. A curve B breaker opens on the start of a motor, a curve C one does not.
* The present `distribution_panel` stays as the cheap panel.
* Known gaps closed here: a loose end of a live wire shocks; the meter names an open knife switch, contactor and wall switch; which screw of a wall switch is the common one.
* A dimmer cuts the wave, so transformers and motors behind it run hot. That needs the waveforms of Phase 12, not more.

**Done when**
* a short in one room leaves the other rooms lit, with three levels of breakers;
* the relay disconnects at 150 V and at 280 V, and the load survives;
* one lamp works from three switches;
* a survival player can rebuild an old house panel without cutting its cables.

## Phase 16b (H1b): Household sources

**Missing effect:** a house lives on coal or on sun. In the rain or at night there is no choice but the generator.

There already: hand crank 100 W, portable generator 1.8 kW, three-phase generator 6 kW (farm, workshop), solar panels.

| New block | Job in real life | Proposed figures |
| --- | --- | --- |
| Small wind turbine on a mast | Charges a battery at night and in storms, when panels do not | rotor of 2 m: 70 W at 5 m/s, 300 W at 8 m/s, 1000 W at 12 m/s; 48 V DC with its own regulator |
| Stream turbine | The same power day and night | 10 l/s over 5 blocks at 60%: 290 W, 48 V DC. One Minecraft day gives 2.4 kWh, as much as 5 or 6 mono panels |
| Balcony inverter | Four panels, one plug, no battery | 800 W; feeds a line that already lives, goes off with it |
| Standby generator | Starts by itself when the grid fails | 3 kW, 230 V, the large size of a portable inverter generator (the small one gives 1.5 to 2 kW; 8 kW would be a machine on wheels, user 2026-12-31); electric starter from a 12 V battery; at 20% efficiency one coal lasts 78 s at full load. It carries the fridge, light and one large device, not the whole house. Works with the transfer switch below |
| Transfer switch | Chooses mains or generator, never both | 40 A, one phase; by hand or by itself |

* The three-phase generator of 6 kW runs at 25% now; real ones reach about 22%. To correct here, so efficiency rises with size: 18, 20, 22%.
* The two turbines belong to the battery, like panels: they never hold the voltage of a house themselves.
* They use the same wind and the same rule for water as the stations of Phase 20, so both are settled **here**, on small blocks.
* Rooftop solar needs nothing new: panels, controller, battery, inverter.

**Done when**
* a house with a battery gets through a rainy Minecraft day on wind or a stream alone;
* each source gives its figure within 5%;
* the balcony inverter stops within 2 ticks when the line fails;
* a second turbine on the same water source gives nothing.

## Phase 17 (G0): Foundations of a large grid

Hardly any new blocks. Checked in the code and with a trial calculation on 2026-12-31:

| Question | Found | What to do |
| --- | --- | --- |
| Can the solver carry 10 kV? | Yes for a source, a line and a resistor: 230 V to 35 kV settle in the first tick. Constant-power loads were not tried | Step limit and tolerance in proportion to the voltage of the network, tests at 10 kV |
| Does a transformer join its sides? | No. It takes the power of its output from its input **a tick later**, one way only, without losses at no load | A real two-winding model in the matrix: ratio, impedance, no-load loss. A short on one side then trips the other, power flows both ways, and many transformers in a row do not lag |
| What do unloaded chunks do? | Their cables leave the network, so a line through them is **cut** | Lines and transformers there stay in the calculation, from saved data. Sources and loads there stand still; a station may keep its own chunks loaded, with a limit in the server config |
| How long can a line be? | One block entity per block of thin wire | A span: one conductor between two poles, stored once like a cord, up to 48 blocks |
| How many devices? | 100 devices on one network took 3.3 ms per tick here, 25 took 0.7 ms; the matrix is dense | Sparse elimination; separate networks solved apart. Target: 200 devices under 2 ms |
| Can generators share a load? | They keep in step, but each has a fixed frequency, and more than 0.5 Hz apart trips them | One frequency per network that sinks with load; each station gives more as it sinks (droop) |
| Reactive power? | Not simulated, though the solver already calculates with complex numbers | Reactance of lines and transformers, power factor of motors |

**Done when**
* all present tests pass unchanged with the new transformer, apart from those that expect the lag;
* a line of 1000 blocks over 20 spans carries power with only its two ends loaded;
* 200 devices take under 2 ms per tick;
* two generators of 6 and 60 kW share 33 kW as 3 to 30, and the frequency is the same everywhere;
* a trip in the middle of a line leaves both halves consistent after a restart of the server.

## Phase 18 (G1): 400 V industry

**Missing effect:** everything three-phase ends at 32 A, about 22 kW.

| Block or item | Job in real life | Proposed figures |
| --- | --- | --- |
| Heavy three-phase cable | Between cabinet and machine | 4 × 35 mm² copper, 0.0005 Ω per block and core, 125 A (87 kW); 4 × 70 mm², 0.00027 Ω, 195 A (135 kW) |
| Power cabinet with moulded-case breaker | Feeds a workshop | 100, 160 and 250 A |
| Three-phase panel and meter | Splits and counts three lines | the one-phase `energy_meter` for three lines, counts both ways |
| Three-phase transformer | One block instead of three | 400 V to 24 V or 230 V, 25 kVA |
| Three-phase energy bridge | Feeds the factories of other mods | 400 V to FE, 50 kW, about 500 FE per tick |
| Capacitor cabinet | Power factor of motors | 25 kvar |
| Busbar trunking | A row of machines without a cable each | 250 A |

* **Who uses 100 kW?** Machines of other mods: 1 FE per tick is 100 W, so 1000 FE per tick are 100 kW. That is the reason for this branch even before a mod with big motors exists.

* **The first stations come with this phase** (generator of 30 and 100 kW, hydro and steam drive, described in Phase 20). Without them nothing but the creative source could feed a workshop.

**Done when** a workshop with 100 kW of loads runs from a steam station through one cabinet, one shorted machine trips alone, and the three-phase
meter agrees with the sum of the loads within 1%.

## Phase 19 (G2): 10 kV lines and substations

**Missing effect:** distance costs nothing, because a house is never far from its generator.

The reason for high voltage, calculated for a three-phase line of AC-50/8 (0.595 Ω/km, 210 A), 1 km:

| Load | At 400 V | At 10 kV |
| --- | --- | --- |
| 10 kW | 15 A, 4% lost | 0.6 A, nothing noticeable |
| 50 kW | 96 A, 33% lost, 301 V left | 2.9 A, 0.02% |
| 100 kW | **impossible**: this line gives at most 67 kW | 5.8 A, 60 W lost |
| 1 MW | impossible | 58 A, 0.6% |

| Block or item | Job in real life | Proposed figures |
| --- | --- | --- |
| Pole, wood and concrete, with insulators | Carries the line | spans up to 48 blocks |
| Aluminium-steel conductor | The line | AC-50/8, as above |
| Transformer 10/0.4 kV | Substation | 100 kVA: 130 W at no load, 1250 W at full load, 4% impedance (EU Tier 2 limits); also 25 and 630 kVA |
| Pole fuse, disconnector | Protects and opens the line; a disconnector must not open under load | arc and damage if it does |
| 10 kV breaker with relay | Protects a line and closes again by itself | one automatic reclosing |
| Surge arrester | Lightning | without it a strike on the line destroys the transformer |
| 10 kV cable | Underground into a town | shielded |

* **Danger:** 10 kV jumps to a body without contact. Rubber gloves for 1000 V do not help; insulating pole and distance do. A wire on the ground makes the ground around it dangerous.
* The multimeter ends at 1000 V: a voltage detector and instrument transformers are needed.
* **No 110 kV.** At 10 kV 1 MW loses 3% over 5 km. Longer distances are rare in Minecraft.

**Done when** the table holds within 5% in a GameTest, a village 1 km away runs from a station through two transformers,
lightning destroys an unprotected transformer and spares a protected one.

## Phase 20 (G3): Power stations

**Missing effect:** the largest source gives 6 kW. The generator and the first two drives are built in Phase 18, the rest here.

**Drive and generator are separate blocks**, joined by a shaft, as in life: steam, water and wind turn the same kind of
machine (agreed 2026-12-31).

* **Generator**: synchronous, three-phase. 30 and 100 kW at 400 V (144 A for 100 kW). 500 kW gives 10 kV directly: 29 A, against 722 A at 400 V, which no cable here carries.
* **Drive**: gives torque to the shaft and follows the frequency. A new source needs a new drive only.
* **API**: the shaft is open, so machines of other mods (Create, for one) can turn a generator.
* The sun has no shaft: a large inverter takes its place.

| Drive or source | Works on | Proposed figures | Role in the grid |
| --- | --- | --- | --- |
| Steam: boiler and turbine | Any furnace fuel, and water | 100 kW at 18%: 1.4 kWh or 41,850 FE per coal, **one coal every 2.1 s**; 500 kW at 22%. Real condensing plants of this size reach 15–25% | Steady load; minutes to start |
| Hydro turbine | Height of falling water | 0.5 m³/s over 10 blocks at 85%: 42 kW. Takes **50 source blocks** at 10 l/s each, so a reservoir | Follows changes best |
| Wind turbine | Height and weather | rotor of 10 m: 9 kW at 8 m/s, 29 kW at 12 m/s | Cheap, but at its own time |
| Solar park with string inverter | Sun | panels in series up to 1000 V, 30 kW on three phases, 140 panels | Day only |
| Grid battery | Evens out the rest | cabinets of LiFePO₄, 50 kW | Takes over within a tick |

* Order of building: water and steam (Phase 18), then wind and sun.
* **No new fuels for now** (user, 2026-12-31): everything that burns uses the fuels of a furnace, as the generators do today. No biofuel, no diesel, no engine drive.
* 100 kW feed about 50 machines of other mods at 20 FE per tick, but burn 574 coal in a Minecraft day, nine stacks: a mine or a tree farm, not a chest. Coal blocks and charcoal must be accepted.
* Nuclear power is left to other mods, through the shaft or `OutputSpec`.

**Done when** each source gives its figure within 5%, all of them run on one line and share a changing load, a foreign mod
turns a generator through the API, and losing the largest station does not switch the others off as long as the rest can carry it.

## Phase 21 (E2): Control wiring

**Missing effect:** automation is redstone only, though real cabinets run on 24 V.

* 24 V supply for a cabinet (120 W), push buttons, signal lamps, a 24 V relay, a time relay, a contactor with a 24 V or 230 V coil that draws power.
* Sensors that switch: voltage, current, temperature, light, water level. They run for years from a CR2032 or Li-SOCl₂ cell, which gives both cells a job inside VoltCraft.
* Redstone in and out on the relay, so both worlds connect.
* The logic itself (controllers, displays, networks) belongs to computer mods. **API:** read a sensor, switch a relay that the player has given over to it.

**Done when** a motor contactor with start, stop and overload works on 24 V alone, and a pump runs by water level.

## Phase 22 (H2): Backup and selling back

* **Three-phase transfer switch**; the one-phase one comes with the standby generator in Phase 16b.
* No separate uninterruptible supply: the power stations of Phase 15b do that job.
* **Hybrid inverter** charges its battery from the grid, on a schedule.
* **Meter for both directions**; the one-phase meter gets a second dial. Money and tariffs stay with integrations.
* A house on three phases: loads spread over the lines, a broken neutral raises the voltage on the weakly loaded one, and the voltage relay of Phase 16 saves the devices.

**Done when** the grid fails and returns ten times and a computer of TactCraft never restarts, and no switching order can join grid and generator.

## Phase 23 (G4): Running a grid

* Station panel: frequency, load, spare power, synchroscope for joining two grids by hand.
* Shedding load by itself when the frequency sinks: first the groups the players marked as unimportant.
* Protection that finds the right place: time grading, distance, reclosing.
* Map of the lines with load and faults, through the API for computer mods.

**Done when** the loss of a station on a grid of 20 consumers costs only marked groups, and the grid can be started again from nothing (black start) with one small generator or a battery.

## To settle before a phase starts

| Phase | Question | Proposal |
| --- | --- | --- |
| 17 | May a power station keep chunks loaded? | Yes, only its own, limit in the server config, off by default on servers |
| 19 | Is a block one metre on a line too? | Yes, as everywhere. A 10 kV line then pays off from some hundred blocks |
| 16b | Where does wind come from? | Height above sea level and weather, one value per region of the map |
| 16b | How is endless water limited? | One source block gives 10 l/s to one turbine only: a stream turbine needs 1, the 42 kW one 50 |

---

## What each component is for

"Works" means the difference is felt in the game today. A phase number means the component exists but its real advantage
is not simulated yet.

### Cables and switchgear

| Component | Job in real life | In the game |
| --- | --- | --- |
| `cable_copper_bare` | Cheapest good conductor, dangerous to touch | Works: shocks from 50 V |
| `cable_copper_insulated` | Single wires for batteries, panels and three phases | Works: thin, any colour anywhere, up to six on one face |
| `cable_mains` | Household wiring | Works: live, neutral and earth in one thin cable |
| `ground_rod` | Earthing | Works: at least 3 blocks deep in soil, ties a supply or a case to the ground |
| `cable_copper_heavy` | High current, low voltage | Works: 120 A |
| `cable_aluminum_transmission` | Long lines: light and cheap | Works: 64 A |
| `cable_steel_fence` | Electric fence, not a power line | Works: shock and knockback |
| `cable_nichrome_heating` | Heating element | Works: burns on touch, thaws snow and ice; heating element for consumer mods |
| `cable_silver_precision` | Least resistance; power contacts | Works: 7% less resistance than copper |
| `cable_gold_bus` | Contacts and connectors, not power lines | Works as a part: BMS board, LTO battery, energy bridge. As a wire it is worse than copper |
| `conduit_superconductor` | No losses at all | Works: end-game, no cooling needed yet |
| `copper_busbar`, `junction_box` | Joining many circuits | Works; the box has a clamp each for L1, L2, L3 and N |
| `wall_gland` | Cables through a wall that stays whole | Works: up to 4 blocks, all cores and earth |
| `light_switch`, `socket_single`, `socket_double`, `extension_lead_5`, `extension_lead_10` | Light and plugs in a house | Works: flat on the wall |
| `distribution_panel` | Splits a house into groups | Works: 32 A main breaker, three 16 A groups; the cheap one |
| `modular_panel_6`, `modular_panel_12` | A breaker for every cable, protection from shock and bad voltage | Works: 15 modules, put in by hand |
| `switch_two_way`, `switch_crossover`, `dimmer`, `timer_switch` | Light from several places, less of it, by the clock | Works |
| `socket_meter`, `socket_outdoor`, `junction_box_outdoor` | What one device uses; wiring beside water | Works |
| `energy_meter` | Tells what a house used | Works: kWh on a dial, never goes back, read through the API |
| `knife_switch`, `contactor_relay` | Manual and remote (redstone) switching | Works |
| `circuit_breaker` | Resettable protection, tolerates inrush | Works; inrush in Phase 11 |
| `residual_current_breaker` | Saves lives: opens on 30 mA through a body | Works: one weak hit, then the circuit is dead |
| `fuse_box` | Cheap one-shot protection | Works |

### Sources, conversion and storage blocks

| Component | Job in real life | In the game |
| --- | --- | --- |
| `solar_panel_polycrystalline`, `solar_panel_monocrystalline` | Cheap and efficient silicon | Works: 170 W and 215 W |
| `solar_panel_thin_film` | Better in diffuse light and heat | Works: 40% in rain against 25% |
| `solar_panel_concentrator` | Best in direct sun, useless without it | Works: 320 W, nothing in rain |
| `charge_controller_mppt` | Matches panel to battery | Works |
| `generator_hand_crank` | Emergency start | Works |
| `generator_portable_inverter` | Power without sun, for fuel | Works; runs in parallel when started on a live line |
| `converter_dc_buck`, `converter_dc_boost` | One direction: cheap, strong, efficient | Works: 94% and 100 A down, 92% and 60 A up |
| `converter_dc_buck_boost` | Input may be above or below the output, as with a battery | Works: both ways, but 90%, 40 A and a costlier recipe |
| `regulator_linear_ldo` | Clean voltage for sensitive electronics behind a switching converter | Works: leaves a hundredth of the ripple, burns the voltage difference |
| `capacitor_bank` | Smooths rectified mains | Works: 100 mF, 600 V DC |
| `transformer_ac_step_down`, `transformer_ac_step_up` | High voltage for distance, low for use | Works |
| `rectifier_bridge` | Cheap AC to DC | Works: 1.4 V drop |
| `generator_three_phase` | Three wires instead of six | Works: 6 kW, 400 V |
| `rectifier_three_phase` | DC bus for big machines without a bulk capacitor | Works: 540 V, 32 A |
| `rectifier_active_synchronous` | Low loss at low voltage | Works: 0.05 V drop, matters at 12–24 V |
| `inverter_square_wave`, `inverter_modified_sine` | Cheap AC for heaters and lamps | Works: distortion lowers the rectified bus and burdens transformers; consumer mods read the waveform |
| `inverter_pure_sine` | AC for everything | Works |
| `inverter_grid_tie` | Feeds an AC grid that already runs, saves its fuel | Works: feeds a running line, leaves the generator 30% load |
| `inverter_hybrid_ess` | Backup: battery takes over when the grid fails | Works: stands by beside a grid, carries the line without one |
| `converter_eu` | Bridge to machines of other mods (FE) | Works |
| `converter_fe` | Bridge from generators of other mods (FE) to 230 V | Works |
| `battery_block_lead_acid` | Cheap, heavy, short-lived | Works: 85% charge efficiency, 500 cycles |
| `battery_block_lifepo4` | Daily storage | Works: 99%, 4000 cycles |
| `battery_block_lto` | Fast charging, cold, extreme life | Works: 10C, 15000 cycles, charges down to -30 °C |
| `battery_block_nicd`, `battery_block_nimh` | Cold and abuse; more capacity but faster self-discharge | Works: NiCd charges down to -20 °C, NiMH loses 30% a month |
| `battery_rack_modular` | Bank built from loose cells | Works |
| `battery_charger` | Charges loose cells from a USB adapter | Works: tray with 4 bays, 5 V, 8.5 W shared, lamps |
| `creative_generator`, `creative_load` | Test bench | Works |

### Loose cells

| Component | Job in real life | In the game |
| --- | --- | --- |
| `battery_18650_li_ion`, `battery_21700_high_drain` | Rechargeable tools; high current | Works in the rack and the charger |
| `battery_cell_nimh`, `battery_cell_nimh_aaa` | Rechargeable replacement for alkaline AA and AAA | AA runs the multimeter, both charge in the charger; lose 30% a month |
| `battery_cell_nicd` | The same for frost | AA runs the multimeter; charges down to -20 °C |
| `battery_cell_alkaline`, `battery_cell_alkaline_aaa` | Ready at once, keeps for years; AAA for small meters and remotes | AA runs the multimeter; AAA runs the clamp meter and tools of other mods; keeps 97% a year |
| `battery_cell_zinc_carbon` | Cheapest cell for small loads | Runs the multimeter; loses 9% a year |
| `battery_coin_cr2032` | Years in a clock or sensor, microamps | Works: keeps 99% a year, 10 Ω inside; used by devices of consumer mods |
| `battery_cell_lisocl2` | Ten years and hard frost in a remote sensor | Works down to -55 °C; used by devices of consumer mods |

Materials (ingots, wafers, MOSFETs, cores, BMS board and so on) exist to craft the components above.
`SurvivalObtainabilityTest` proves that every item except the two creative blocks can be made from ores and vanilla items.

### What the planned devices are built from

| Device | Parts | Missing part |
| --- | --- | --- |
| Clamp meter, oscilloscope (14) | Multimeter parts, `transformer_core_laminated`, `bms_logic_board` | — |
| Thermal camera (14) | `bms_logic_board`, spyglass as the lens | — |
| Gloves, strippers, spare fuses (14) | `rubber_sheet`, leather, iron, `fuse_alloy_ingot` | — |

---

## Phase 9: API for consumer mods (DONE)

Built 2026-12-24, API version 1.0.0. Guide: `docs/api.md`.
* A device is described by its terminals, kind of load, voltage and current type; VoltCraft solves it on AC and DC. It gets volts, amps, watts, frequency, waveform and a status back every tick.
* Sources, reading any circuit, battery bays for tools, and built-in batteries for phones and laptops.
* The API is a separate source set and jar that cannot see the mod. The example mod in `src/example` compiles against it alone, so using an internal class fails the build.
* The multimeter, terminal labels and cables work with foreign devices, also with those of a mod that treats VoltCraft as optional.
* Fuel: one coal is 1 kg at 27.9 MJ/kg and 18% efficiency, 1.4 kWh, 116 s at full load.
* First consumer: the computers of TactCraft.

All criteria are covered by `ApiGameTests`: 3000 W at 230 V draws 13 A within 1%, 64% of the power at 80% voltage, brownout and surge, chunk reload, breaking, the meter on foreign devices.

### Figures for the authors of consumer mods
Real devices, for guidance: incandescent lamp 60 W, LED lamp of the same light 9 W, small electric furnace 3000 W (13 A at 230 V),
0.75 kW motor 4.3 A running and 26 A starting. Melting 1 kg of iron takes 0.55–0.8 kWh in real furnaces; thirty seconds at 3000 W are 0.6 kWh (× 24).

| Energy source | Energy | At 0.6 kWh per item | 9 W lamps for a night (10 min of play, 4 h of use) |
| --- | --- | --- | --- |
| One mono panel, one Minecraft day | 0.43 kWh | 0.7 | 12 |
| One full LiFePO₄ block | 4.8 kWh | 8 | 133 |
| One coal in the generator | 1.4 kWh | 2.3 | 39 |

## Phase 14: Shock protection, water, remaining instruments, tools and bench

* **Water**: a bare live conductor in or next to water shocks whoever swims near it, weaker with distance. Insulated wires and plain rain do nothing. Checked when an entity is in the water, not per cable per tick (law 1). ✅ Done (`ShockHazard`).
* **Earth** ✅ done (`Earthing`, `GroundRodBlock`): a ground rod at least 3 blocks deep, a yellow-green wire, and the earth core of mains cables and cords. All of it is part of the solved network: live on earth is a short circuit, leaks draw power, and a supply without earth floats.
* **Instruments** ✅ done: clamp meter (live and highest current, leaks in an earth wire), oscilloscope (waveforms and ripple of Phases 11 and 12), thermal camera.
* **Tools** ✅ done: gloves, pliers that cut and join the ends of laid wires, fuse cartridges of 10 to 64 A, battery bench (health, resistance, charging cells inside a tool).
* Details: [[tools/instruments-and-safety|Tools and safety]].

**Done when**
* a swimmer next to a bare 230 V cable is hurt, next to an insulated wire or a dead cable not;
* gloves stop the shock, a residual-current breaker cuts it off;
* a bare line in the rain works as before.

Covered by `ShockGameTests`, `EarthingGameTests` and `InstrumentGameTests`, except the rain: nothing in the code depends on it.

---

## Done

### Phases 1–6
* **Kernel** (`ElectricalKernel`, `GridManager`): one Newton solve per electrical island per tick, no ticking cables. Contract: `docs/kernel.md`.
* **Conversion**: DC-DC converters, transformers, rectifiers, inverters, with GUIs. [[conversion/power-converters|Power converters]], [[conversion/inverters|Inverters]].
* **Solar**: panels, MPPT with Bulk, Absorption and Float, hand crank and portable generator. [[generation/solar-panels|Solar]].
* **Energy Bridge** `converter_eu`: 100 W of 230 V AC gives 1 FE/t (25 W before 0.9). `converter_fe` goes the other way at the same rate; each loses 5%.

### Phase 6.5: Core stabilisation
* Breaker (32 A) and fuse (30 A) measure current and act; passive switchgear are plain grid nodes. [[conductors/switchgear|Switchgear]].
* CI runs unit tests and GameTests. Every cable of a charging circuit is proven necessary.

### Phase 6.6: Port to NeoForge 1.21.1
* Worlds from 1.21.11 cannot be opened.

### Phase 6.7: Physics correction
* A full battery takes no current, an empty one gives none, primary cells never charge.
* Resting and charging voltage are separate; the MPPT charges to what the connected pack needs, then floats.
* Storage runs 24 times faster than the clock: one mono panel fills a LiFePO₄ block in about 11 Minecraft days.
* Cables gain resistance with heat and fail at their insulation limit. Hot ones burn, and thaw snow and ice.
* Sunlight, panel heat, silver and gold ampacity, rectifier losses and cell venting temperatures follow real figures.
* The waveform of an inverter reaches rectifiers and transformers.
* A line of N cables has the resistance of N blocks, ends included. One cable between two devices can burn, and at a joint of two gauges the weaker burns first (`WireAccuracyTest`).
* Galena yields silver (one ore in four), without which panels, MPPT and lithium blocks could not be crafted. Dandelions yield rubber.

### Phase 6.8: Foundations (with Phase 8)
Laid before the multimeter and the consumers so that neither has to be rewritten.
* **One way to read a point**: `GridManager.readingAt(pos)`. Shocks and burns use it.
* **Cables removed before solving** (`ReducedNetwork`): every node without a device is eliminated exactly, so straight runs, dead ends and solid fields of cable all cost the solver nothing. With 10 devices a tick takes about 0.15 ms for 400 cables in runs (13 ms before) and 0.67 ms for a field of 2048. Every cable keeps its own temperature and burns alone; voltages and currents match the full solution (`ReducedNetworkTest`).
* **Frequency and phase per source**. A transformer passes both on; meters read the same at any phase angle.
* **Air temperature**: plains 20 °C, snow line 0 °C, desert 40 °C, Nether 50 °C as daily means; about 4 °C colder per 100 blocks above y 80; ±5 °C over the day (±10 °C in dry biomes), warmest at tick 9000, fading out 8 blocks under the surface. Loose cells in an inventory follow it.
* **Frequency relays**: AC sources more than 0.5 Hz apart in one circuit all disconnect after 5 ticks. Converters latch a trip, the fuel generator opens a breaker (empty hand closes it), the creative generator switches off.
* **Save format**: wear per cable, last check time per cell, factory charge of new cells and blocks. A mined battery block keeps its charge and wear.

### Phase 7: Multimeter
* `voltcraft:multimeter`, crafted empty. Sneak + right-click opens the bay: 2 × AA of one kind, alkaline, zinc-carbon, NiMH or NiCd. The cells are stored as whole items and keep charge, health and temperature.
* A cable shows voltage to the farthest rail of its circuit, AC or DC with frequency, amps, temperature, and the voltage to the point measured before. A device shows volts, amps and watts per terminal pair.
* When nothing works it names the reason (`DeviceFault`), and the side of a bare terminal. `CircuitProbe` does the reading, only when someone asks.
* It draws 9.1 mW, 3.5 mA from two fresh NiMH cells, as measured on a real handheld meter, and switches off 15 minutes of game time after the last measurement. A pair of alkaline cells lasts about 500 hours of use. Creative players need cells too. Tests: `MultimeterGameTests`.

### Cell charger
* `voltcraft:battery_charger`: tray with four bays for any rechargeable loose cell, 4.2–5.6 V by a USB cable from `voltcraft:adapter_usb`, 8.5 W at most, 90% efficient (assumed). The cells that still charge share the power, 2 A per bay at most; a lamp per bay, red or green.
* Constant current (0.5 C, 2 A at most), then a falling one, then off. Draws less when the supply sags. Window, multimeter and hoppers know when a cell is done. Tests: `BatteryChargerGameTests`.

### Phase 10: Cells in time and cold

* **Self-discharge** per 30 Minecraft days: NiMH 30%, NiCd 17%, lead-acid 4%, lithium 2%, zinc-carbon 0.8%, alkaline 0.25%, CR2032 and Li-SOCl₂ 0.08%. A loose cell remembers when its charge was last right and the loss is taken when somebody carries, charges or racks it (`CellCare`); battery blocks catch up also for the time their chunk was unloaded.
* The time mark moves in steps of about 0.5% loss, so cells made in the same period still stack.
* **Frost.** Lithium-ion, LiFePO₄ and NiMH refuse to charge below 0 °C, lead-acid below -15, NiCd below -20, LTO below -30. Below -10 to -55 °C, by chemistry, a cell gives nothing until it warms up. The meter reports `TOO_COLD`, a tool `FROZEN`.
* Cells inside a tool follow the air around the player too.

### Phase 11: A real AC grid

* **Phase**: a source starting on a live line falls into step with it; one starting alone has an angle of its own. Two lines more than 20° apart (or with live and neutral swapped) trip every source when they are joined. Way out: reset one, then the other.
* **Grid-tie inverter**: pushes current into a line another source keeps at 85–115% of 230 V, 84 ticks after that line became stable. It takes over load until the generator is down to 30% of its rating, or until its DC input sags to 80% of its open voltage (the best working point of a panel). Without a grid it gives nothing, from the next tick on.
* **Hybrid inverter**: stands by while another source holds its line and carries it alone otherwise.
* **Starting current**: `InputSpec.starting(6, 1)` in the API.
* **Protection** corrected to real curves: the breaker takes 13 s at twice its rating, the fast fuse 1 s. Covered by `AcGridGameTests` and `StartingCurrentTest`.

### Phase 11b: Three-phase supply

* `generator_three_phase`: 6 kW, three lines of 230 V to neutral and 400 V between each other, 25% efficiency (one coal is 48 s at full load). L1 back, L2 left, L3 right, neutral front.
* `rectifier_three_phase`: six diodes, no bulk capacitor. Its output is the mean of six pulses, 1.35 times the voltage between lines: 540 V. With a line missing it falls to about 310 V.
* **Transformer**: three single-phase transformers make a bank; each keeps the angle of its line.
* **API**: `InputSpec.threePhase` and `OutputSpec.threePhase`; the port gives each line and the `PhaseOrder`. A balanced load works with its neutral open and reports a brownout when a line is missing.
* Covered by `ThreePhaseGameTests`, `PhaseOrderTest` and `WireAccuracyTest.threeLinesLoseHalfOfWhatThreePairsLose`.

### Phase 12: Power quality

* **Ripple** is carried per DC network, peak to peak as a fraction of the voltage (`Waveform.ripple`). The roughest source sets it.
* Rectifier: the load lives on the capacitors between two pulses, so ripple is current / (pulses per second × farads). 10 mF inside; 2 A at 24 V give 8%. A square wave leaves almost none.
* Three-phase rectifier 14% without any capacitor, switching converter 2%, linear regulator a hundredth of its input, battery none.
* `capacitor_bank` (100 mF) and batteries on the network smooth it. The meter shows it on a cable; other mods read it from their port. Guide value 1%.
* Covered by `RippleGameTests`.

### Phase 12b: House wiring
* Thin coloured wires on walls, mains cable, junction box, wall switch, sockets, distribution panel, plugs and extension leads: [[conductors/house-wiring|House Wiring]].
* `InputSpec.plug()` in the API.
* Tested in the game: plus and minus in one block, corners and climbing over a block, a house with panel, socket and switch, selective tripping, an extension lead that burns under 26 A, plugs moved by clicks, saving (`WiringGameTests`).
* Screws of a pair sit on one face and wires run right to them; inverters and generators have 0 to 3 sockets of their own (`ScrewsAndSocketsGameTests`).
* A bare cable across two screws is a short circuit with consequences per device (`ShortCircuitGameTests`).

## Known gaps outside the phases
* The saved wear per cable (`GridManager.getCableWear`) was made for corrosion and has no use now.
* A multimeter never burns out, not even above its 1000 V rating: it shows OL.
* The AC side of a converter draws power as a resistor; reactive power is not simulated (Phase 17).
* Battery blocks open their BMS at 60 °C and never explode; only loose cells do.
* Overheated cables do not set fire to blocks (`Blocks.FIRE` deferred).
* The superconductor needs no cooling.
* Cables have resistance but no inductance. At 50 Hz that is negligible for thin wires and an error of a few percent for heavy copper.
* Air temperature ignores rain and season. Cover above a cable is measured when its network is rebuilt. Cells in chests keep their temperature until someone takes them.
* The number of devices is now what costs time: 50 devices on one network take about 1.5 ms per tick, 100 about 10 ms. Phase 17.
* The energy meter is for one phase; it has no dial for energy fed back (Phases 18 and 22).
* A socket has 230 V only by custom: it passes on whatever its cable carries.
* The supply side of a plain `light_switch` is chosen by direction, so with three wires the wrong one may be the common one. Two-way and crossover switches have named screws.

## Idea for another mod: small loads

**Not part of VoltCraft** (rule 5, confirmed by the user on 2026-12-31): loads belong to mods on the API. The list stays only as an
idea for such a mod and as a check of which adapters are worth making. Usual figures of such devices, *proposed*.
More of it: [[ideas/consumer-mod|Idea: a consumer mod]].

| Device | Supply | Power | Why it is interesting |
| --- | --- | --- | --- |
| Phone, radio set | USB 5 V | 10 W while charging | Has a battery of its own; planned for TactCraft |
| Laptop | USB-C 20 V | 65 W | Refuses a weak charger or charges slowly |
| Desk lamp, night light | USB 5 V | 5 W, 1 W | Light without wiring a room |
| LED strip | 12 V or 24 V | 4.8 W per block | Dims at the far end at 12 V, hardly at 24 V |
| Router, repeater | 12 V | 8 W | Runs day and night; drops out in a brownout |
| Camera, motion sensor | 12 V | 5 W, 0.5 W | A long thin cable to the yard |
| Electric lock, bell | 12 V | 6 W, 3 W for a moment | Door opens by a button or by failure of the supply |
| Speaker | USB or 12 V | 10 W | Hums on a bare rectifier |
| Fan | 12 V | 3 W | Cools computers and inverters |
| Soldering iron | 24 V | 60 W | Tool for a workbench of electronics |
| Camping fridge, small pump | 12 V | 45 W, 40 W | Straight from a car battery, no inverter |
| Clock, thermometer, remote | CR2032 or AAA | below 1 mW | Years on one cell |

* Everything small in a house together, a strip of 5 blocks, router, camera and a phone, takes 47 W: 0.38 kWh in a Minecraft day, nearly all that **one** mono panel gives (0.43 kWh before the losses of controller and battery).
* A lead-acid block of 1.44 kWh lights that strip for 2.5 hours of play.
* **First set for the consumer mod:** LED strip, desk lamp, electric lock with bell, fan. Together they use 5, 12 and 24 V, a long cable, a short peak and ripple.
