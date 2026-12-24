# VoltCraft Implementation Plan & Roadmap

This page is the single source of truth for project status. Other pages (`core-idea.md`, category pages, `Readme.md`) link here instead of restating it. Dated history lives in [[log|Activity Log]].

## Rules of this plan

1. **Every component has the job it has in real life.** If a component seems pointless in the game, the simulation is missing the effect it exists for. Add the effect; do not delete the component (decided 2026-12-24).
2. **A phase is done when its "Done when" list passes** in unit tests or GameTests, and the phase has been played once in the client.
3. **Physics is real, time is not.** Volts, amps and watts are real units. Storage and ageing run 72 times faster (`STORAGE_TIME_SCALE`): one Minecraft day is one real day.
4. **Figures come from real devices or are computed from physics** (decided 2026-12-24). Those marked *proposed* are not settled and need the user's approval before the phase starts.

## Roadmap at a glance

| Phase | Scope | Missing effect it adds | Status |
| --- | --- | --- | --- |
| 1–6 | Materials, cables, storage, kernel, conversion, solar, Energy Bridge | — | ✅ Done |
| 6.5–6.8 | Protection, NeoForge 1.21.1 port, physics correction, foundations | — | ✅ Done in code, client play-test open |
| 7 | Multimeter | Seeing volts and amps | ✅ Done |
| 8 | Performance of large grids | — | ✅ Done with 6.8 |
| 9 | First consumers and energy balance | A reason to generate power | ⏭ Next |
| 10 | Cells in time and cold, small devices | Self-discharge, temperature | Queued |
| 11 | A real AC grid and the motor | Synchronisation, inrush current | Queued |
| 11b | Three-phase supply | Three wires instead of six, motors that start by themselves | Queued |
| 12 | Power quality and electronics | Ripple | Queued |
| 13 | Weather | Corrosion, water | Queued |
| 14 | Remaining instruments, tools, bench and PPE | — | Queued |
| — | Ideas, not committed: insulation fire, flow batteries, graphite blocks | — | — |

Phases 10–13 are independent of each other and can be swapped.

## What each component is for

"Works" means the difference is felt in the game today. A phase number means the component exists but its real advantage
is not simulated yet.

### Cables and switchgear

| Component | Job in real life | In the game |
| --- | --- | --- |
| `cable_copper_bare` | Cheapest good conductor, dangerous to touch | Works: shocks from 50 V |
| `cable_copper_insulated` | Household wiring | Works: conducts through its two bare ends only, so lines can lie side by side; the insulation fails first |
| `cable_copper_heavy` | High current, low voltage | Works: 120 A |
| `cable_aluminum_transmission` | Long lines: light and cheap | Works: 64 A |
| `cable_steel_fence` | Electric fence, not a power line | Works: shock and knockback |
| `cable_nichrome_heating` | Heating element | Works: burns on touch, thaws snow and ice; furnace element in Phase 9 |
| `cable_silver_precision` | Least resistance; power contacts, where current rubs off the tarnish | Phase 13 |
| `cable_gold_bus` | Never corrodes; signals and connectors, where even a thin film matters | Phase 13 |
| `conduit_superconductor` | No losses at all | Works: end-game, no cooling needed yet |
| `copper_busbar`, `junction_box` | Joining many circuits | Works |
| `knife_switch`, `contactor_relay` | Manual and remote (redstone) switching | Works |
| `circuit_breaker` | Resettable protection, tolerates inrush | Works; inrush in Phase 11 |
| `fuse_box` | Cheap one-shot protection | Works |

### Sources, conversion and storage blocks

| Component | Job in real life | In the game |
| --- | --- | --- |
| `solar_panel_polycrystalline`, `solar_panel_monocrystalline` | Cheap and efficient silicon | Works: 170 W and 215 W |
| `solar_panel_thin_film` | Better in diffuse light and heat | Works: 40% in rain against 25% |
| `solar_panel_concentrator` | Best in direct sun, useless without it | Works: 320 W, nothing in rain |
| `charge_controller_mppt` | Matches panel to battery | Works |
| `generator_hand_crank` | Emergency start | Works |
| `generator_portable_inverter` | Power without sun, for fuel | Works; fuel balance in Phase 9, parallel running in Phase 11 |
| `converter_dc_buck`, `converter_dc_boost` | One direction: cheap, strong, efficient | Works: 94% and 100 A down, 92% and 60 A up |
| `converter_dc_buck_boost` | Input may be above or below the output, as with a battery | Works: both ways, but 90%, 40 A and a costlier recipe |
| `regulator_linear_ldo` | Clean voltage for sensitive electronics behind a switching converter | Phase 12; today only its losses show |
| `transformer_ac_step_down`, `transformer_ac_step_up` | High voltage for distance, low for use | Works |
| `rectifier_bridge` | Cheap AC to DC | Works: 1.4 V drop |
| `rectifier_active_synchronous` | Low loss at low voltage | Works: 0.05 V drop, matters at 12–24 V |
| `inverter_square_wave`, `inverter_modified_sine` | Cheap AC for heaters and lamps | Works: distortion lowers the rectified bus and burdens transformers; motors in Phase 11 |
| `inverter_pure_sine` | AC for everything | Works |
| `inverter_grid_tie` | Feeds an AC grid that already runs, saves its fuel | Phase 11; today it behaves as a sine inverter |
| `inverter_hybrid_ess` | Backup: battery takes over when the grid fails | Phase 11; today a strong sine inverter |
| `converter_eu` | Bridge to machines of other mods (FE) | Works |
| `battery_block_lead_acid` | Cheap, heavy, short-lived | Works: 85% charge efficiency, 500 cycles |
| `battery_block_lifepo4` | Daily storage | Works: 99%, 4000 cycles |
| `battery_block_lto` | Fast charging, cold, extreme life | Works: 10C, 15000 cycles; cold in Phase 10 |
| `battery_block_nicd`, `battery_block_nimh` | Cold and abuse; more capacity but faster self-discharge | Phase 10 |
| `battery_rack_modular` | Bank built from loose cells | Works |
| `creative_generator`, `creative_load` | Test bench | Works |

### Loose cells

| Component | Job in real life | In the game |
| --- | --- | --- |
| `battery_18650_li_ion`, `battery_21700_high_drain` | Rechargeable tools; high current | Rack works; 18650 runs the multimeter |
| `battery_cell_nimh`, `battery_cell_nicd` | Rechargeable replacement for AA; NiCd for cold | Runs the multimeter; differences in Phase 10 |
| `battery_cell_alkaline` | Ready at once, keeps for years | Runs the multimeter; shelf life in Phase 10 |
| `battery_cell_zinc_carbon` | Cheapest cell for small loads | Runs the multimeter; short shelf life in Phase 10 |
| `battery_coin_cr2032` | Years in a clock or sensor, microamps | Phase 10: small devices |
| `battery_cell_lisocl2` | Ten years and hard frost in a remote sensor | Phase 10: remote sensor |

Materials (ingots, wafers, MOSFETs, cores, BMS board and so on) exist to craft the components above.
`SurvivalObtainabilityTest` proves that every item except the two creative blocks can be made from ores and vanilla items.

### What the planned devices are built from

| Device | Parts | Missing part |
| --- | --- | --- |
| Multimeter (7) | `mosfet_power_transistor`, `copper_magnet_wire`, `rubber_sheet`, glass pane, redstone | — |
| Incandescent lamp (9) | Glass, charcoal (carbon filament, as in the first lamps), `cable_copper_bare` | — |
| LED lamp (9) | `doped_wafer_p`, `doped_wafer_n`, `silver_nugget`, glass pane | — |
| Electric furnace (9) | `cable_nichrome_heating`, terracotta, iron, `contactor_relay` | — |
| Clock (10) | Quartz, `copper_magnet_wire`, redstone, glass pane | — |
| Remote sensor (10) | `mosfet_power_transistor`, `rubber_sheet`, quartz, redstone | — |
| Motor (11) | `copper_magnet_wire`, `transformer_core_laminated`, iron | — |
| Capacitor bank (12) | `filter_capacitor_electrolytic`, `copper_busbar` | The block itself |
| Logic controller (12) | `mosfet_power_transistor`, `silicon_wafer`, gold nugget, `filter_capacitor_electrolytic` | — |
| Clamp meter, oscilloscope (14) | Multimeter parts, `transformer_core_laminated`, `bms_logic_board` | — |
| Thermal camera (14) | Oscilloscope parts, lens | Germanium: a by-product of sphalerite, as silver is of galena |
| Gloves, strippers, spare fuses (14) | `rubber_sheet`, leather, iron, `fuse_alloy_ingot` | — |

---

## Phase 9: First consumers and energy balance

Device figures are taken from real devices. The rate of smelting follows from physics, not from taste.

| Device | Supply | Power | What the player gets |
| --- | --- | --- | --- |
| Incandescent lamp | 12 V or 230 V, AC or DC | 60 W | Light level 15, dims with voltage |
| LED lamp | 12 V DC | 9 W, the same light | Light level 15, goes out below 9 V |
| Electric furnace (nichrome element) | 230 V, AC or DC | 3000 W, 13 A | One item in 10 s, as fast as a plain furnace, without fuel |

Why 3000 W and 10 s: ten seconds are 12 minutes of game time (× 72), so one item takes 0.6 kWh. Melting 1 kg of iron
needs 0.34 kWh in theory and 0.55–0.8 kWh in real furnaces. One item therefore stands for about 1 kg of metal.
The furnace is too much for the square-wave inverter (1500 W) and all the modified-sine one can give (3000 W).

What these figures lead to (one night is 12 hours of game time):

| Energy source | Energy | Items smelted | LED lamps for a night | Incandescent lamps for a night |
| --- | --- | --- | --- | --- |
| One mono panel, one day | 1.3 kWh | 2 | 12 | 2 |
| One full LiFePO₄ block | 4.8 kWh | 8 | 44 | 7 |
| One coal in the generator (planned) | 1.4 kWh | 2.3 | 13 | 2 |
| One coal in the generator (today) | 2.9 kWh | 4.8 | 27 | 4 |

* About 28 panels keep one furnace running through a sunny day. Heat is expensive and light is cheap, as in life.
* The generator gets 1 kg of coal: 27.9 MJ/kg at 18% efficiency (small generators reach 15–20%) is 1.4 kWh,
  or 39 s at full load instead of today's 80 s. Other fuels scale alike.
* A new battery block has the charge it ships with in life: lithium and nickel 30%, lead-acid full. Done in 6.8.
* The portable generator (1800 W) cannot run the furnace alone; it charges a battery that does.
* Every device uses `ElectricalState`: brownout slows, surge above 1.3 × maximum destroys.

**Done when**
* the item counts above hold in a GameTest within 10%;
* at 80% voltage the furnace gives 64% of its power (one item in 15.6 s) and the incandescent lamp dims;
* a new LiFePO₄ block gives 1.4 kWh and no more;
* a survival player can go from the first panel to a lit, heated base without the Energy Bridge.

## Phase 10: Cells in time and cold, small devices

* **Self-discharge** per Minecraft day, by chemistry. Orders of magnitude: NiMH about 30% a month, NiCd 15–20%, lead-acid 3–5%, Li-ion 1–4%, alkaline 2–3% a year, Li-SOCl₂ about 1% a year. Exact values to be set from datasheets.
* **Frost.** Biome temperature already reaches battery blocks, cables, panels and converters (6.8), and resistance rises with cold. Loose cells follow the air around the player who carries them. Missing: the refusal to charge: lithium-ion and LiFePO₄ refuse to charge below 0 °C, LTO, NiCd and Li-SOCl₂ keep working.
* **Small devices**: a clock with a display on a CR2032 (15 µA, about 600 days); a remote sensor with redstone output on a Li-SOCl₂ cell.
* Computed when a cell is looked at (time passed since `voltcraft:battery_checked_at`), not every tick.

**Done when**
* after 30 days in a chest a NiMH cell has lost about 30% and an alkaline cell under 1%;
* in a snowy biome LiFePO₄ takes no charge while LTO does;
* a CR2032 has used about a sixth of its charge after 100 days in the clock, and collapses under a tool;
* the remote sensor works in frost where an alkaline cell fails.

## Phase 11: A real AC grid and the motor

* **Frequency and phase** belong to the running grid. Every source already has its own (6.8), and sources of different frequency in one circuit disconnect. Missing: joining two sources of one frequency but different phase.
* **Grid-tie inverter**: follows a running AC grid and feeds current into it; stops within 2 ticks when the grid is gone (law 6). Its real use here is beside the portable generator, which then burns less fuel. The generator keeps a minimum load of about 30%.
* **Hybrid inverter**: carries its loads from the battery when the grid fails, returns when it is back.
* **Motor**: 0.75 kW, 230 V, 4.3 A running and 26 A starting (6 times). What it drives (pump, grinder) is to be agreed. Heats up on square and modified sine.

**Done when**
* a grid-tie inverter alone gives nothing, and beside a generator cuts its fuel use by the solar share;
* pulling the generator leaves the hybrid's loads running and the grid-tie off;
* the breaker survives a motor start that blows a fuse of the same rating;
* a motor on a square wave runs hotter than on a sine.

## Phase 11b: Three-phase supply

* Three AC lines, each 120° behind the last, and one neutral: 230 V from line to neutral, 400 V between lines. The kernel already solves this (`WireAccuracyTest.threePhasesShareOneNeutral`); the devices are missing.
* **Why anyone wants it**: with equal loads the neutral carries nothing, so three wires do the work of six and waste half as much. Power is steady instead of pulsing, so a motor starts by itself and runs smoothly.
* **Devices**: three-phase generator, transformer, bridge rectifier (six diodes, about 540 V DC from 400 V) and motor. Lamps and the furnace stay single-phase and are spread over the lines.
* **Phase order matters**: swapping two lines makes the motor turn backwards.
* Insulated cables make the four wires practical: they lie side by side without touching.

**Done when**
* three equal loads leave the neutral at 0 A, and unequal ones do not;
* the same power over three wires loses half of what it loses over single-phase pairs of the same cable;
* swapping two lines reverses the motor, and a missing line stops it from starting;
* the multimeter shows 230 V to neutral and 400 V between lines.

## Phase 12: Power quality and electronics

* **Ripple** on DC, carried per network like the waveform: high behind a rectifier, small behind a switching converter, none from a battery or a linear regulator. Capacitors reduce it.
* **Electronics** that need clean power: a logic controller or computer resets above 1% ripple, the limit computer power supplies are built to (120 mV on 12 V).

**Done when**
* the controller fails behind a bare rectifier, works from a battery, and works behind buck + linear regulator;
* the linear regulator wastes the voltage difference as heat, so using it for power is a bad idea.

## Phase 13: Weather

* **Corrosion**: a cable under rain or water slowly gains resistance. Bare copper and steel fast, aluminium slowly, silver only while it carries little current, gold never. Insulation protects until it is damaged.
* **Water** around a bare live conductor shocks swimmers and leaks current.
* Computed from elapsed time when the grid is rebuilt or measured, not per cable per tick (law 1). The saved wear per cable exists (`GridManager.getCableWear`), nothing raises it yet.

**Done when**
* after 30 rainy days a bare copper line has measurably more resistance and a gold one has none;
* silver keeps its lead under heavy current and loses it on a signal line;
* the multimeter shows which cable is bad.

## Phase 14: Remaining instruments, tools, bench and PPE

* Clamp meter, oscilloscope (shows the waveform and ripple of Phases 11 and 12), thermal camera.
* Insulated gloves, wire strippers (turn the ends of an insulated cable already laid), battery charging bench, spare fuses.
* Details: [[tools/instruments-and-safety|Tools and safety]].

---

## Done

### Phases 1–6
* **Kernel** (`ElectricalKernel`, `GridManager`): one Newton solve per electrical island per tick, no ticking cables. Contract: `docs/kernel.md`.
* **Conversion**: DC-DC converters, transformers, rectifiers, inverters, with GUIs. [[conversion/power-converters|Power converters]], [[conversion/inverters|Inverters]].
* **Solar**: panels, MPPT with Bulk, Absorption and Float, hand crank and portable generator. [[generation/solar-panels|Solar]].
* **Energy Bridge** `converter_eu`: 25 W of 230 V AC gives 1 FE/t.

### Phase 6.5: Core stabilisation
* Breaker (32 A) and fuse (30 A) measure current and act; passive switchgear are plain grid nodes. [[conductors/switchgear|Switchgear]].
* CI runs unit tests and GameTests. Every cable of a charging circuit is proven necessary.

### Phase 6.6: Port to NeoForge 1.21.1
* Worlds from 1.21.11 cannot be opened.

### Phase 6.7: Physics correction
* A full battery takes no current, an empty one gives none, primary cells never charge.
* Resting and charging voltage are separate; the MPPT charges to what the connected pack needs, then floats.
* Storage runs 72 times faster than the clock: one mono panel fills a LiFePO₄ block in about 4 game days.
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
* `voltcraft:multimeter`, crafted empty. Sneak + right-click opens the bay: 1 × 18650, 2 × alkaline or zinc-carbon, 3 × NiMH or NiCd. The cells are stored as whole items and keep charge, health and temperature.
* A cable shows voltage to the farthest rail of its circuit, AC or DC with frequency, amps, temperature, and the voltage to the point measured before. A device shows volts, amps and watts per terminal pair.
* When nothing works it names the reason (`DeviceFault`), and the side of a bare terminal. `CircuitProbe` does the reading, only when someone asks.
* One measurement costs 30 mA for 12 minutes of game time; creative players need no cells. Tests: `MultimeterGameTests`.

## Known gaps outside the phases
* The meter's reasons know breakers, fuses and tripped devices, but an open knife switch or contactor only shows as "no return path".
* A multimeter never burns out, not even above its 1000 V rating: it shows OL.
* The AC side of a converter draws power as a resistor; reactive power and phase angle are not simulated. Phase 11 decides how much of it is needed.
* Battery blocks open their BMS at 60 °C and never explode; only loose cells do.
* Overheated cables do not set fire to blocks (`Blocks.FIRE` deferred).
* The superconductor needs no cooling.
* Cables have resistance but no inductance. At 50 Hz that is negligible for thin wires and an error of a few percent for heavy copper.
* All devices still start at phase 0; Phases 11 and 11b change that.
* Air temperature ignores rain and season. Cover above a cable is measured when its network is rebuilt. Cells in chests keep their temperature until someone takes them.
* The number of devices is now what costs time: 50 devices on one network take about 1.5 ms per tick, 100 about 10 ms.
* A free bare end of an insulated cable does not shock anyone yet.
