# Tools, Diagnostic Instruments & Safety Equipment

> [!NOTE]
> **Status:** everything on this page is in the game (Phases 7 and 14). Checked by `MultimeterGameTests`, `InstrumentGameTests`, `ShockGameTests` and `EarthingGameTests`.

Part of the [[../core-idea|VoltCraft Core Idea & Architecture]] specification.

---

## 1. Modular Battery Bay & Cell Replacement System

All powered electronic instruments, diagnostic meters, and portable tools in VoltCraft feature **modular, replaceable battery bays**. 

### 1.1 Non-Destructive Cell Lifecycles & Tool Crafting
* **No Batteries in Crafting Recipes:** Powered tools are crafted strictly as unpowered chassis with empty internal battery bays and electrical contact springs. Batteries are never consumed as permanent crafting components.
* **Degradation & Hot-Swapping:** Real chemical cells degrade over time (State of Health / SOH % decreases with cycle count and thermal strain). When a cell exhausts its charge or permanently degrades in capacity, players pop open the tool's compartment and replace or recharge the cell.
* **In-Game Interaction:**
  * **Shift + Right-Click** in the air with the tool in hand opens the **Battery Compartment GUI**.

### 1.2 Battery sizes
A tool takes the cells its real counterpart takes. The multimeter takes two AA cells in series: 3.0 V alkaline or zinc-carbon, 2.4 V NiMH or NiCd. The clamp meter takes two AAA, the oscilloscope and the thermal camera one 18650 each.

* **Series Sum Calculation:**
  $$V_{\text{bay}} = \sum_{i=1}^{N} V_{\text{cell}, i}$$
* **Brownout Protection:** If $V_{\text{bay}} < V_{\text{min}}$ ($< 2.0\text{ V}$), the device refuses to take readings.
* **Wrong cells do not fit:** the bay takes only its own size, so no tool can get too much voltage.
* **Individual Cell Health Tracking:** Each slotted cell maintains its own Minecraft 1.21 `DataComponentTypes` (`voltcraft:battery_charge`, `voltcraft:battery_health`, `voltcraft:battery_temperature`).

---

## 2. Tool & Safety Crafting Recipes

All powered tools produce **Empty Chassis** with spring-loaded battery contacts.

### 2.1 Digital Multimeter (`voltcraft:multimeter`) — implemented
* **Battery bay:** 2 × AA of one kind: alkaline, zinc-carbon, NiMH or NiCd. Sneak + right-click opens it.
* **Supply:** 9.1 mW: 3.5 mA at 2.6 V, [measured by Keysight](https://powersupply.blogs.keysight.com/2012/06/battery-drain-analysis-of-handheld-hp.html). Off 15 minutes of game time after the last measurement. Two alkaline cells last about 500 hours, the figure [Fluke gives for the 17B+](https://www.fluke.com/en-us/product/electrical-testing/digital-multimeters/fluke-17b-plus). Refuses below 2.0 V.
* **Right-click a cable:** volts to the farthest rail of the circuit, AC or DC and frequency, amps, temperature, and volts to the point measured before (two probes).
* **Right-click a device:** volts, amps and watts, for a converter on both sides. It reads the device instead of opening its window.
* **Reasons it can name:** protection tripped, not running, battery empty, no return path (with the side of a bare terminal), interrupted by a tripped breaker or fuse, no working source, AC instead of DC or the reverse, voltage too low or too high.
* **Recipe (empty chassis):**
  ```
  [ Rubber Sheet       ] [ Glass Pane       ] [ Rubber Sheet       ]
  [ Copper Magnet Wire ] [ Power MOSFET     ] [ Copper Magnet Wire ]
  [ Rubber Sheet       ] [ Redstone Dust    ] [ Rubber Sheet       ]
  ```

### 2.2 Clamp Meter (`voltcraft:clamp_meter`)
* **Battery bay:** 2 × AAA, as in a [Fluke 323](https://www.manualslib.com/manual/1541789/Fluke-323.html?page=12). Draw 20 mW, an assumption: no source gives a figure.
* **Right-click one wire** to put the clamp on. While the player holds it within 6 blocks it shows the current now and the highest since, which catches the surge of a starting motor.
* **A mains cable reads 0 A**: the currents there and back cancel out. Clamp a single wire.
* **An earth wire shows the leakage**, so it leads to the wet device.
* **Recipe:**
  ```
  [ Iron Nugget     ] [ Transformer Core   ] [ Iron Nugget     ]
  [ Iron Ingot      ] [ Copper Magnet Wire ] [ Iron Ingot      ]
  [ Insulated Cable ] [ Power MOSFET       ] [ Insulated Cable ]
  ```

### 2.3 Oscilloscope Tablet (`voltcraft:oscilloscope_tablet`)
* **Battery bay:** 1 × 18650, 1.4 W: about 8 hours, as sellers state for [handheld scopes with 3000 mAh](https://www.diyfixtool.com/products/fnirsi-5012h-anti-burn-digital-oscilloscope-support-waveform-storage). It drains only while its window is open.
* **Right-click a wire or a device** for two periods of voltage and current: RMS, peak, frequency, distortion, phase angle; ripple on DC; three curves on a three-phase port; the temperature of the wire or device, where it is known. On a converter the clicked input side shows the input, any other side the output.
* The curve is drawn from the figures the grid keeps (`WaveShape`): a sine, the steps of a cheap inverter, or a sawtooth ripple. The current is drawn with the shape of the voltage, moved by the phase angle.
* **Recipe:**
  ```
  [ Glass Pane     ] [ Glass Pane      ] [ Glass Pane     ]
  [ Gold Wire      ] [ BMS Logic Board ] [ Gold Wire      ]
  [ Aluminum Ingot ] [ Copper Busbar   ] [ Aluminum Ingot ]
  ```

### 2.4 Thermal Imaging Camera (`voltcraft:thermal_imaging_camera`)
* **Battery bay:** 1 × 18650, 2.35 W: a [FLIR E4](https://www.meilhaus.de/cosmoshop/default/articleMedia/flir-ex/en/Datasheet_FLIR_E4_en.pdf) runs about 4 hours on [9.4 Wh](https://mm.digikey.com/Volume0/opasdata/d220001/medias/docus/6592/t199362accdatasheet.pdf).
* **Hold right-click:** cables, wires and devices within 10 blocks take the colour of their temperature, twice a second. The scale goes from the air to the hottest one, at least 20 °C apart. Walls hide what is behind them.
* Devices whose temperature is not simulated keep their own look. Those of other mods report it with `temperature(...)` (API 1.4).
* **Recipe** (the spyglass gives the lens):
  ```
  [ Spyglass         ] [ Gold Nugget     ] [ Aluminum Ingot ]
  [ Pure Silica Dust ] [ BMS Logic Board ] [ Iron Ingot     ]
  [ Aluminum Ingot   ] [ Copper Busbar   ] [ Aluminum Ingot ]
  ```

### 2.5 Wire Stripper Pliers (`voltcraft:wire_stripper_pliers`)
* 500 uses. Right-click a thin wire near one of its ends: a joined end is cut, a loose one is joined to what lies there. An end cut off a terminal stays off until the pliers join it.
* **Recipe:**
  ```
  [ Iron Ingot   ] [ Shears       ]
  [ Rubber Sheet ] [ Iron Ingot   ]
  [ Rubber Sheet ] [ Rubber Sheet ]
  ```

### 2.6 Insulated Electrician's Gloves (`voltcraft:electrician_gloves`) — implemented
* Held in either hand they stop shocks up to $1000\text{ V}$ from bare cables. 250 uses, one per half second of contact; repaired with rubber sheets.
* Useless in water, where the current goes through the whole body.
* Crafting Table:
  ```
  [ Rubber Sheet ] [    None    ] [ Rubber Sheet ]
  [ Rubber Sheet ] [ Leather    ] [ Rubber Sheet ]
  [ Rubber Sheet ] [ Leather    ] [ Rubber Sheet ]
  ==> Yields: 1x Electrician Gloves
  ```

### 2.7 Fuse cartridges (10, 16, 32 and 64 A)
* For `voltcraft:fuse_box`, which is built empty. Behaviour: [[../conductors/switchgear|Switchgear]].
* Shapeless, 4 at a time, from one `fuse_alloy_ingot`, a body and a cap:

| Item | Body | Cap |
|---|---|---|
| `fuse_cartridge_10a` | glass pane | copper magnet wire |
| `fuse_cartridge_16a` | glass pane | iron nugget |
| `fuse_cartridge_32a` | glass pane | bare copper wire |
| `fuse_cartridge_64a` | terracotta | silver nugget |

### 2.8 Battery Test Bench (`voltcraft:battery_bench`)
* Has a mains plug: 230 V AC, 3 W at rest, 85% efficient (both assumed).
* One place for a loose cell or a whole tool. For each cell: charge, health, mAh left, internal resistance, open-circuit voltage.
* Charges the rechargeable cells inside a tool without taking them out, each on its own, by the same rules as `battery_charger` (`CellCharging`). Primary cells are only measured.
* **Recipe:**
  ```
  [ Iron Ingot       ] [ Multimeter      ] [ Iron Ingot      ]
  [ Bridge Rectifier ] [ Crafting Table  ] [ Buck Converter  ]
  [ Insulated Cable  ] [ BMS Logic Board ] [ Insulated Cable ]
  ```

---

## 3. Electric shocks (`ShockHazard`)
* A shock needs a way for the current: from a bare cable through the body to the ground, or between two bare conductors of different voltage.
* **The ground is a way back only when the supply is earthed** (3.1). One wire of a floating supply does nothing; both at once shock.
* On an earthed supply the voltage to the ground counts, so its neutral is harmless.
* **Dry:** from 50 V. **In water:** from 25 V, up to 4 blocks through connected water, divided by 1 + distance. Once per second.
* Damage is volts / 25: 9 at 230 V.
* Insulated wires are safe and can be laid under water; water does not wash them away.
* **`voltcraft:residual_current_breaker`**: a 32 A breaker that also opens when current leaves the circuit behind it: through a body, a wet device or an earth wire on a live conductor. A shock between two conductors is invisible to it. The body takes 1 damage. Breakers on other branches stay closed. Behind a transformer or inverter it does not see the shock, as in real life: their output is a circuit of its own.
* Not simulated: shocks from terminals and busbars.

### 3.1 Wet devices and earthing (`Earthing`, `voltcraft:ground_rod`)
* **Fault:** a live device with water in or beside its block leaks from its live terminal to its metal case through 1 kΩ. Rain does not count.
* **The earth is part of the solved network** (`WireGraph.addEarth`, `EarthFacts`): yellow-green wires, the earth cores of mains cables and cords, and rods are conductors with their real resistance. Earth wires heat up and burn like others.
* **Earthing a supply:** lead a yellow-green wire from a rod to the case of the source. AC sources (generators, inverters, transformers) have their neutral joined to the case inside. For DC lead the earth wire by hand onto the minus cable or busbar.
* The soil is one conductor without resistance; only the rods have one. Circuits that share an earth stay separate for meters.

| Supply | Case of a wet device | What happens at 230 V |
|---|---|---|
| floating | no earth wire | nothing, there is no way back |
| earthed | no earth wire (single wires) | full voltage on the case: a shock by touch or in water |
| earthed | its own rod, 33.5 Ω each | 7 V on the case; 0.22 A flows through both rods |
| any | mains cable or earth wire from the source | case at the neutral's voltage; 0.23 A returns through the earth core |

* The leak is drawn from the source and opens a residual-current breaker (30 mA) within a second. An ordinary breaker does not see it.
* **A live conductor on the earth wire** of an earthed supply is a short circuit: an ordinary breaker opens. Through two rods and soil only a few amperes flow, so only a residual-current breaker does.
* **Rod:** place it on soil and add sections to its head. Below 3 blocks it does not count. R = (ln(8L/d) − 1) / (2π · Σ 1/ρ), d = 16 mm, one metre per block, 8 blocks at most. Several rods work in parallel.

| Soil | ρ, Ω·m | 3 blocks | 8 blocks |
|---|---|---|---|
| Clay, mud | 40 | 13 Ω | 6 Ω |
| Dirt, grass | 100 | 34 Ω | 15 Ω |
| Sand, gravel in water | 100 | 34 Ω | 15 Ω |
| Dry sand, gravel | 1000 | 335 Ω | 145 Ω |

* Stone stops the rod. In dry sand one short rod leaves 58 V on the case, still a shock: drive it deeper or add rods.
* Simplified: only water breaks down insulation, not wear; a bare cable lying on soil is not joined to it; the power a body takes is not drawn from the source.
