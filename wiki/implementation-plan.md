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
| — | Ideas, not committed: insulation fire, flow batteries, graphite blocks | — | — |

Phase 13 (corrosion) was dropped on 2026-12-24: slow upkeep without a decision for the player, and insulated wires would not corrode anyway. Its water moved to phase 14.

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
| `distribution_panel` | Splits a house into groups | Works: 32 A main breaker, three 16 A groups |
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
| `battery_charger` | Charges loose cells from USB or a car socket | Works: 4 bays, 5 V or 12 V DC |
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
* `voltcraft:battery_charger`: four independent bays for any rechargeable loose cell. 4.5–16 V DC, at most 3 A from the supply (15 W from 5 V), 90% efficient. Get 5 V from the buck converter or the linear regulator.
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
* The meter's reasons know breakers, fuses and tripped devices, but an open knife switch or contactor only shows as "no return path".
* A multimeter never burns out, not even above its 1000 V rating: it shows OL.
* The AC side of a converter draws power as a resistor; reactive power is not simulated.
* Battery blocks open their BMS at 60 °C and never explode; only loose cells do.
* Overheated cables do not set fire to blocks (`Blocks.FIRE` deferred).
* The superconductor needs no cooling.
* Cables have resistance but no inductance. At 50 Hz that is negligible for thin wires and an error of a few percent for heavy copper.
* Air temperature ignores rain and season. Cover above a cable is measured when its network is rebuilt. Cells in chests keep their temperature until someone takes them.
* The number of devices is now what costs time: 50 devices on one network take about 1.5 ms per tick, 100 about 10 ms.
* A loose end of a wire does not shock anyone yet.
* The energy meter is for one phase; it has no dial for energy fed back.
* A socket has 230 V only by custom: it passes on whatever its cable carries.
* The supply side of a wall switch is chosen by direction, so with three wires the wrong one may be the common one.
