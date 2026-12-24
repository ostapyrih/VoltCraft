# Tools, Diagnostic Instruments & Safety Equipment

> [!NOTE]
> **Status:** the multimeter (`voltcraft:multimeter`) and its battery bay work (Phase 7), and so do the gloves (`voltcraft:electrician_gloves`).
> All other tools and the charging bench below are design notes for Phase 14.

Part of the [[../core-idea|VoltCraft Core Idea & Architecture]] specification.

---

## 1. Modular Battery Bay & Cell Replacement System

All powered electronic instruments, diagnostic meters, and portable tools in VoltCraft feature **modular, replaceable battery bays**. 

### 1.1 Non-Destructive Cell Lifecycles & Tool Crafting
* **No Batteries in Crafting Recipes:** Powered tools are crafted strictly as unpowered chassis with empty internal battery bays and electrical contact springs. Batteries are never consumed as permanent crafting components.
* **Degradation & Hot-Swapping:** Real chemical cells degrade over time (State of Health / SOH % decreases with cycle count and thermal strain). When a cell exhausts its charge or permanently degrades in capacity, players pop open the tool's compartment and replace or recharge the cell.
* **In-Game Interaction:**
  * **Shift + Right-Click** in the air with the tool in hand opens the **Battery Compartment GUI**.
  * Alternatively, combine the tool with compatible battery cells in a 2x2 or 3x3 crafting grid to insert/swap cells.

### 1.2 Battery sizes
A tool takes the cells its real counterpart takes. The multimeter takes two AA cells in series: 3.0 V alkaline or zinc-carbon, 2.4 V NiMH or NiCd. Planned: two AAA for the clamp meter, one 18650 for the oscilloscope and the thermal camera.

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
* **Chassis:** Induction clamp probe for live circuits.
* **Battery Bay:** Accepts $1\times$ 18650 Li-Ion ($3.7\text{ V}$) OR $2\times$ Alkaline / Zinc-Carbon ($3.0\text{ V}$).
* **Functions:** Non-invasive AC/DC current measurement through cables without disconnecting circuits.
* Crafting Table (Empty Chassis):
  ```
  [ Iron Nugget        ] [ Transformer Core ] [ Iron Nugget        ]
  [ Iron Ingot         ] [ Copper Magnet Wire] [ Iron Ingot        ]
  [ Insulated Cable    ] [ Copper Nugget    ] [ Insulated Cable    ]
  ==> Yields: 1x Clamp Meter (Empty Battery Bay)
  ```

### 2.3 Oscilloscope Tablet (`voltcraft:oscilloscope_tablet`)
* **Chassis:** High-speed graphical waveform analyzer.
* **Battery Bay:** Accepts $1\times$ 18650 Li-Ion ($3.7\text{ V}$) OR $1\times$ 21700 cell OR $3\times$ NiMH cells ($3.6\text{ V}$).
* **Functions:** Opens GUI rendering live AC/DC waveform graphs, frequency ($f$), THD %, and phase angle ($\phi$).
* Crafting Table (Empty Chassis):
  ```
  [ Glass Pane         ] [ Glass Pane       ] [ Glass Pane         ]
  [ Gold Wire          ] [ BMS Logic Board  ] [ Gold Wire          ]
  [ Aluminum Ingot     ] [ Copper Busbar    ] [ Aluminum Ingot     ]
  ==> Yields: 1x Oscilloscope Tablet (Empty Battery Bay)
  ```

### 2.4 Thermal Imaging Camera (`voltcraft:thermal_imaging_camera`)
* **Chassis:** Infrared micro-bolometer camera.
* **Battery Bay:** Accepts $1\times$ 18650 Li-Ion ($3.7\text{ V}$) OR $1\times$ 21700 cell OR $2\times$ Alkaline cells ($3.0\text{ V}$).
* **Functions:** Renders a real-time thermal HUD overlay: highlights overheating cables, overloaded transformers, and shaded solar panel hot-spots.
* Crafting Table (Empty Chassis):
  ```
  [ Optical Glass Lens ] [ Gold Nugget      ] [ Aluminum Ingot     ]
  [ Pure Silica Dust   ] [ BMS Logic Board  ] [ Iron Ingot         ]
  [ Aluminum Ingot     ] [ Copper Busbar    ] [ Aluminum Ingot     ]
  ==> Yields: 1x Thermal Imaging Camera (Empty Battery Bay)
  ```

### 2.5 Wire Stripper & Crimper Pliers (`voltcraft:wire_stripper_pliers`)
* Non-powered hand tool ($500$ uses). Strips insulated cables to bare wire, cuts cables instantly, and crimps lug connectors.
* Crafting Table:
  ```
  [ Iron Ingot   ] [ Shears       ] [    None    ]
  [ Rubber Sheet ] [ Iron Ingot   ] [    None    ]
  [ Rubber Sheet ] [ Rubber Sheet ] [    None    ]
  ==> Yields: 1x Wire Stripper Pliers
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

### 2.7 Sacrificial Cartridge Fuses (10A, 16A, 32A, 64A)
* Sacrificial lead-tin alloy elements for `voltcraft:fuse_box`.
* **10A Fuse (`voltcraft:fuse_cartridge_10a`):**
  Crafting Table (Shapeless): `[ Glass Pane ] + [ Lead-Tin Fuse Alloy ] + [ Copper Nugget ]` $\to$ 4x
* **16A Fuse (`voltcraft:fuse_cartridge_16a`):**
  Crafting Table (Shapeless): `[ Glass Pane ] + [ Lead-Tin Fuse Alloy ] + [ Iron Nugget ]` $\to$ 4x
* **32A Fuse (`voltcraft:fuse_cartridge_32a`):**
  Crafting Table (Shapeless): `[ Glass Pane ] + [ Lead-Tin Fuse Alloy ] + [ Bare Copper Wire ]` $\to$ 4x
* **64A Industrial Fuse (`voltcraft:fuse_cartridge_64a`):**
  Crafting Table (Shapeless): `[ Ceramic / Terracotta ] + [ Lead-Tin Fuse Alloy ] + [ Silver Nugget ]` $\to$ 4x

### 2.8 Battery Charger & Diagnostic Bench (`voltcraft:battery_charger_station`)
* **Stationary Diagnostic Workstation:** Placed in the world and connected to an electrical circuit ($12\text{--}240\text{V}$ AC/DC).
* **Slots & Capacity:** Features 4 multi-chemistry cell charging bays and 1 tool chassis dock.
* **Functions:**
  * Recharges 18650, 21700, NiCd, and NiMH cells following proper CC/CV multi-stage charging algorithms.
  * Direct tool charging: docks any modular powered tool (multimeter, thermal camera, oscilloscope) to recharge its installed cells in-situ without needing manual extraction.
  * Diagnostic Cycle: Performs battery health diagnostic cycling, reporting exact real-world remaining capacity (mAh), internal resistance ($m\Omega$), and State of Health (SOH %).
* **Crafting Table:**
  ```
  [ Iron Ingot             ] [ Digital Multimeter ] [ Iron Ingot             ]
  [ Pure Sine Inverter     ] [ Crafting Table     ] [ Buck DC Converter      ]
  [ Insulated Copper Cable ] [ BMS Logic Board    ] [ Insulated Copper Cable ]
  ==> Yields: 1x Battery Charger Station
  ```

---

## 3. Electric shocks (`ShockHazard`)
* A shock needs a bare cable, a body and the ground. The minus or neutral of every source counts as earthed, so only the voltage to it matters: touching the neutral is harmless.
* **Dry:** from 50 V. **In water:** from 25 V, up to 4 blocks through connected water, divided by 1 + distance. Once per second.
* Damage is volts / 25: 9 at 230 V.
* Insulated wires are safe and can be laid under water; water does not wash them away.
* **`voltcraft:residual_current_breaker`**: a 32 A breaker that also opens when a body is hurt behind it. The body takes 1 damage. Breakers on other branches stay closed. Behind a transformer or inverter it does not see the shock, as in real life: their output is a circuit of its own.
* Not simulated: shocks from terminals and busbars.

### 3.1 Wet devices and earthing (`Earthing`, `voltcraft:ground_rod`)
* **Fault:** a live device with water in or beside its block leaks from its live terminal to its metal case through 1 kΩ. Rain does not count.
* **Without earth** the case has the full voltage: a click on it with a bare hand, or swimming beside it, is a shock.
* **With earth** the case has V · R / (R + 1 kΩ): 7.5 V at 230 V and 33.5 Ω, which is harmless. The leak, 0.22 A, opens every residual-current breaker feeding the device within a second (30 mA needed). An ordinary breaker does not see it.
* **Rod:** place it on soil and add sections to its head. Below 3 blocks it does not count. R = (ln(8L/d) − 1) / (2π · Σ 1/ρ), d = 16 mm, one metre per block, 8 blocks at most. Several rods work in parallel.

| Soil | ρ, Ω·m | 3 blocks | 8 blocks |
|---|---|---|---|
| Clay, mud | 40 | 13 Ω | 6 Ω |
| Dirt, grass | 100 | 34 Ω | 15 Ω |
| Sand, gravel in water | 100 | 34 Ω | 15 Ω |
| Dry sand, gravel | 1000 | 335 Ω | 145 Ω |

* Stone stops the rod. In dry sand one short rod leaves 58 V on the case, still a shock: drive it deeper or add rods.
* Simplified: the power lost in the leak is not drawn from the source, and a live wire touching the earth wire is not a short.
