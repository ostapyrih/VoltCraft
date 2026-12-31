# Power Converters: DC-DC, AC Transformers & Rectifiers

Part of the [[../core-idea|VoltCraft Core Idea & Architecture]] specification.

---

## 1. Overview of Power Conversion

In VoltCraft's realistic electrical grid, devices and transmission lines operate at differing voltage levels and distinct AC/DC waveforms:
* Long-distance transmission lines run at high voltage ($kV$) to reduce $I^2 R$ line losses.
* Industrial AC motors run at intermediate AC voltages ($400\text{V} / 230\text{V}$ at $50\text{ Hz}$).
* Logic devices, computers, and sensors run at low DC voltages ($5\text{V}, 12\text{V}, 24\text{V}, 48\text{V}$).
* Batteries operate on dynamic chemistry-dependent DC voltages ($1.2\text{V}\text{--}48\text{V}$ at $0\text{ Hz}$).

---

## 2. Waveform & Frequency Operating Constraints

Each conversion topology enforces physical AC vs DC waveform contracts:

| Conversion Topology | Permitted Input Frequency | Output Frequency | Behavior on Incompatible Waveform |
| :--- | :--- | :--- | :--- |
| **DC-DC Converter** (Buck, Boost, Buck-Boost, LDO) | **$0\text{ Hz}$ (DC Only)** | **$0\text{ Hz}$ (DC)** | Trips offline (`tripped = true`) if AC ($>0\text{ Hz}$) is detected. |
| **Inverter** (Square Wave, Modified, Pure Sine, Hybrid) | **$0\text{ Hz}$ (DC Only)** | **$50.0\text{ Hz}$ (AC)** | Trips offline (`tripped = true`) if AC is fed into DC input terminals. |
| **Transformer** (Step-Down, Step-Up) | **$>0\text{ Hz}$ (AC Only)** | **$50.0\text{ Hz}$ (AC)** | Trips offline (`tripped = true`) if DC ($0\text{ Hz}$) is applied (core saturation short-circuit). |
| **Rectifier** (Bridge, Active Synchronous) | **Any (AC or DC)** | **$0\text{ Hz}$ (DC)** | Converts AC to DC. Safe pass-through if fed DC. |

---

## 3. DC-DC Converter Topologies (Switched-Mode SMPS)

> **Code source:** `simulation/conversion/ConverterType.java` — exact ratings.
> GUI offers only `[5V] / [12V] / [24V] / [48V]` presets. Output law:
> BUCK $\min(V_{\text{in}}, V_{\text{set}})$, BOOST $\max(V_{\text{in}}, V_{\text{set}})$,
> BUCK_BOOST $V_{\text{set}}$, LDO $V_{\text{set}}$ iff $V_{\text{in}} \ge V_{\text{set}}$ else $0$.
> LDO efficiency is dynamic $\eta = V_{\text{out}} / V_{\text{in}}$.

| Type | Block ID | $\eta$ (nom.) | Max $I$ | Default $V$ | $V_{\text{in}}$ range | Linear |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| Buck | `voltcraft:converter_dc_buck` | $0.94$ | $100\text{ A}$ | $12\text{ V}$ | $8\text{--}60\text{ V}$ | no |
| Boost | `voltcraft:converter_dc_boost` | $0.92$ | $60\text{ A}$ | $48\text{ V}$ | $10\text{--}40\text{ V}$ | no |
| Buck-Boost / SEPIC | `voltcraft:converter_dc_buck_boost` | $0.90$ | $40\text{ A}$ | $24\text{ V}$ | $8\text{--}60\text{ V}$ | no |
| Linear LDO | `voltcraft:regulator_linear_ldo` | dynamic ($V_{\text{out}}/V_{\text{in}}$) | $5\text{ A}$ | $5\text{ V}$ | $6\text{--}35\text{ V}$ | **yes** ($P_{\text{loss}} = (V_{\text{in}} - V_{\text{out}}) \cdot I$) |

```
       Buck (Step-Down)                     Boost (Step-Up)
        Switch      Inductor                 Inductor       Diode
  Vin ───[ / ]──┬───[ L ]───┬── Vout   Vin ───[ L ]───┬────[ >| ]───┬── Vout
                │           │                         │             │
              [ |< ]      [===] C                   [ / ] Switch  [===] C
              Diode         │                         │             │
  GND ──────────┴───────────┴── GND    GND ───────────┴─────────────┴── GND
```

1. **Buck (Step-Down):** $V_{\text{out}} = D \cdot V_{\text{in}}$ where $D = t_{\text{on}}/T_s$. Steps $48\text{V} \to 12\text{V}/5\text{V}$ ($\eta \approx 92\text{--}96\%$).
2. **Boost (Step-Up):** $V_{\text{out}} = \frac{V_{\text{in}}}{1 - D}$. Steps $12\text{V} \to 48\text{V}/400\text{V}$ ($\eta \approx 88\text{--}94\%$).
3. **Buck-Boost & SEPIC:** Stabilizes erratic fluctuating solar/wind inputs ($12\text{--}60\text{V} \to 24\text{V}$).
4. **Linear LDO Regulators:** Low-noise dynamic pass transistor ($P_{\text{loss}} = (V_{\text{in}} - V_{\text{out}}) \cdot I$). Converts excess voltage directly into heat.

---

## 4. AC Transformers & Rectifiers

### 4.1 AC Transformers
$$\frac{V_s}{V_p} = \frac{N_s}{N_p} = a \qquad \frac{I_s}{I_p} = \frac{1}{a}$$
* Code (`TransformerType`): both units $5000\text{ VA}$, $\eta = 0.96$ on a sine, $0.943$ on a square wave.
  Step-Down $a = 24/230$ ($230\text{ V} \to 24\text{ V}$); Step-Up $a = 230/24$ ($24\text{ V} \to 230\text{ V}$).
* Uses laminated silicon steel cores to reduce hysteresis ($P_h \propto f \cdot B_{\text{max}}^{1.6}$) and eddy current losses.
* Strictly requires alternating magnetic flux ($f > 0$). Applying continuous DC causes zero back-EMF, resulting in near dead-short conditions and instantaneous breaker trip.

### 4.2 AC-DC Rectifiers & Filtering
* **Bridge Rectifier** (`RectifierType.BRIDGE`): $1.40\text{ V}$ drop ($2 \times 0.7\text{ V}$ Si),
  $\eta = 0.99 \cdot V_{dc} / (V_{dc} + 1.40)$, $32\text{ A}$ max. DC bus: $V_{\text{dc}} = \max(0, V_{\text{rms}} \cdot k - 1.40)$,
  where the crest factor $k$ is $\sqrt{2}$ for a sine and $1$ for a square wave or DC ([[conversion/inverters|waveforms]]).
* **Active Synchronous Rectifier** (`ACTIVE_SYNCHRONOUS`): $0.05\text{ V}$ MOSFET drop,
  $\eta = 0.99 \cdot V_{dc} / (V_{dc} + 0.05)$, $64\text{ A}$ max.
* **Capacitor Smoothing:** Output ripple voltage $V_{\text{ripple}} \approx \frac{I_{\text{load}}}{2 f C}$. Sensitive computing logic crashes if ripple exceeds $\pm 5\%$.
* **Mandatory for Battery Charging:** Any AC generation must be routed through a Rectifier before connecting to stationary battery blocks or battery racks.

### 4.3 Rotary Energy Bridge — 230 V AC to E (`voltcraft:converter_eu`)
> Code: `simulation/conversion/EuConverterLogic.java`, `block/conversion/EuConverterBlock.java`,
> NeoForge energy capability (`Capabilities.EnergyStorage.BLOCK`, FE). Display name: **Rotary Energy Bridge (230V AC to FE)**;
> registry/class IDs stay `converter_eu` / `EuConverter*` for save compat.
* **Strict AC gate (rear face only):** $207\text{--}253\text{ V}$ ($230\text{ V} \pm 10\%$), $f \ge 40.0\text{ Hz}$.
  DC ($f < 40\text{ Hz}$) → `DC REJECT`, $0\text{ E}$; $V < 207\text{ V}$ → brownout, $0\text{ E}$;
  $V > 253\text{ V}$ → surge trip latch until reset; thermal trip at $125^\circ\text{C}$.
* **Conversion:** $100\text{ W}$ of output $\to 1\text{ FE/tick}$, $(P - 5\text{ W}) \times 0.95 / 100$ FE/t (fractional accumulator),
  buffer $2500\text{ FE}$, extraction $\le 128\text{ FE/t}$ on non-input faces.
  Demand $= \text{needed FE} \times 100 / 0.95 + 5\text{ W}$ (needed capped at $32\text{ FE/t}$).
* **Rate (changed 2026-12-30 from 25 W):** time runs 24 times faster here, so 1 FE is 120 J. One coal is 1.4 kWh from the
  portable generator and gives about 40,000 FE; at 25 W it was 160,000, several times what generators of other mods make of it
  (20 to 30 FE/t for 1600 ticks). A mono panel at noon gives under 2 FE/t.
* **Losses (fixed 2026-12-30):** heat is what went in minus what became FE. Before, all power became FE and 5 % heat was
  added on top, and FE pulled out by a machine was not counted as output, so the bridge took it all for heat.
* **Single source of truth (fixed 2026-10):** converted energy lands in the TR storage buffer
  (capacity-clamped; overgeneration past full is lost as heat), and the logic counter mirrors it.
  Previously conversion accumulated in a logic-side counter that the vanilla tick clobbered back
  to the buffer level every tick: the buffer never filled, demand never tapered, total grew while
  stored stayed $0$, and the bridge cooked itself on $805\text{ W}$ of unrelenting loss.
* **Kernel measurement seam (fixed 2026-10):** input power/current/frequency are fed into the
  logic from the previously solved operating point inside `tickElectrical` (AC frequency resolved
  from the owning island's $\omega$; unknown island reads as DC → rejected), then demand/thermal
  update and the next demand is staged. Previously `onPowerReceived` was never called, so demand
  sat at $0\text{ W}$ forever on a live feed. Vanilla `tick()` now only moves TR energy and hands
  over the moved volume; all electrical discrete updates live in the kernel seam.
* **Recipe** (`converter_eu.json`, pattern `GMG/TLT/IRI`): gold bus cable + MOSFET +
  laminated core + heavy copper cable + iron + redstone → 1x.

### 4.4 Energy Bridge — FE to 230 V AC (`voltcraft:converter_fe`)
> Code: `block/entity/conversion/FeInverterBlockEntity.java`, `block/conversion/FeInverterBlock.java`.
* 3000 W, 230 V 50 Hz sine, L and N at the back, two sockets in front; FE goes in at the sides, top and bottom.
* Takes $(P / 0.95 + 5\text{ W}) / 100$ FE/t from a buffer of 2500 FE, which takes up to 128 FE/t.
* On from 250 FE, off below 40, so every tick of output is paid for and a weak supply does not make it flicker.
* Both bridges in a circle run down (`IntegrationGameTests.testBridgesInACircleRunDown`).

---

## 5. Converter Crafting Recipes

> Exact patterns from `src/main/generated/data/voltcraft/recipe/converter_*.json`,
> `transformer_*.json`, `rectifier_*.json`, `regulator_*.json`.
> Previous wiki entries (terracotta bases, comparator/steel-sheet variants, shapeless LDO) were stale.

### 5.1 Buck Step-Down Converter (`voltcraft:converter_dc_buck`)
```
Pattern ADA/MWE/ICI (A = aluminum, D = schottky, M = MOSFET, W = magnet wire,
E = capacitor, I = iron ingot, C = bare Cu):
[ Aluminum Ingot ] [ Schottky Diode     ] [ Aluminum Ingot ]
[ Power MOSFET   ] [ Magnet Wire        ] [ Capacitor      ]
[ Iron Ingot     ] [ Bare Copper Wire   ] [ Iron Ingot     ]
==> Yields: 1x Buck Step-Down Converter
```

### 5.2 Boost Step-Up Converter (`voltcraft:converter_dc_boost`)
```
Pattern AWA/MDE/ICI:
[ Aluminum Ingot ] [ Magnet Wire      ] [ Aluminum Ingot ]
[ Power MOSFET   ] [ Schottky Diode   ] [ Capacitor      ]
[ Iron Ingot     ] [ Bare Copper Wire ] [ Iron Ingot     ]
==> Yields: 1x Boost Step-Up Converter
```

### 5.3 Universal Buck-Boost / SEPIC Converter (`voltcraft:converter_dc_buck_boost`)
```
Pattern AWE/MBD/IWI (B = BMS board):
[ Aluminum Ingot ] [ Magnet Wire      ] [ Capacitor      ]
[ Power MOSFET   ] [ BMS Board        ] [ Schottky Diode ]
[ Iron Ingot     ] [ Magnet Wire      ] [ Iron Ingot     ]
==> Yields: 1x Universal Buck-Boost Converter
```

### 5.4 Linear LDO Voltage Regulator (`voltcraft:regulator_linear_ldo`)
```
Pattern AAA/RMR/CEC — SHAPED (not shapeless), 1x yield:
[ Aluminum Ingot   ] [ Aluminum Ingot   ] [ Aluminum Ingot   ]
[ Rubber Sheet     ] [ Power MOSFET     ] [ Rubber Sheet     ]
[ Bare Copper Wire ] [ Capacitor        ] [ Bare Copper Wire ]
==> Yields: 1x Linear LDO Regulator
```

### 5.5 AC Step-Down Transformer (`voltcraft:transformer_ac_step_down`)
```
Pattern ILI/WLC/TCT (I = iron ingot, L = laminated core, W = magnet wire,
C = bare Cu, T = terracotta):
[ Iron Ingot     ] [ Laminated Core   ] [ Iron Ingot     ]
[ Magnet Wire    ] [ Laminated Core   ] [ Bare Copper Wire ]
[ Iron Ingot     ] [ Terracotta       ] [ Iron Ingot     ]
==> Yields: 1x AC Step-Down Transformer (230V to 24V)
```

### 5.6 AC Step-Up Transformer (`voltcraft:transformer_ac_step_up`)
```
Pattern ILI/CLW/TCT (magnet wire and bare Cu swapped vs step-down):
[ Iron Ingot     ] [ Laminated Core   ] [ Iron Ingot     ]
[ Bare Copper Wire ] [ Laminated Core ] [ Magnet Wire    ]
[ Iron Ingot     ] [ Terracotta       ] [ Iron Ingot     ]
==> Yields: 1x AC Step-Up Transformer (24V to 230V)
```

### 5.7 Full-Wave Bridge Rectifier (`voltcraft:rectifier_bridge`)
```
Pattern RDR/DED/CDC (R = rubber, D = schottky diode, E = capacitor, C = bare Cu):
[ Rubber Sheet     ] [ Schottky Diode ] [ Rubber Sheet     ]
[ Schottky Diode   ] [ Capacitor      ] [ Schottky Diode   ]
[ Bare Copper Wire ] [ Schottky Diode ] [ Bare Copper Wire ]
==> Yields: 1x Bridge Rectifier
```

### 5.8 Active Synchronous Rectifier (`voltcraft:rectifier_active_synchronous`)
```
Pattern AMA/MBM/CEC (A = aluminum, M = MOSFET, B = BMS, C = bare Cu, E = capacitor):
[ Aluminum Ingot   ] [ Power MOSFET   ] [ Aluminum Ingot   ]
[ Power MOSFET     ] [ BMS Board      ] [ Power MOSFET     ]
[ Bare Copper Wire ] [ Capacitor      ] [ Bare Copper Wire ]
==> Yields: 1x Active Synchronous Rectifier
```

---

## 6. Terminals

Both screws of a pair sit side by side on one face; plus or live is on the left of someone looking at it.

| Device | Back | Front | Side |
| --- | --- | --- | --- |
| DC-DC converters, linear regulator, MPPT controller | input + and − | output + and − | — |
| Transformers | input L and N | output L and N | — |
| Rectifiers | input L and N | output + and − | — |
| Three-phase rectifier | L1 L2 L3 N | output + and − | — |
| Inverters | battery + and − | sockets | output L and N, on the viewer's left when looking at the front |
| Energy bridge to FE | input L and N | FE | FE |
| Energy bridge from FE | output L and N | sockets | FE |

Colours: red +, black −, brown L, blue N, grey L3. A blue stripe marks an input, a green one an output. A face with several screws takes thin wires or a mains cable; a whole-block cable touches both screws and shorts them ([[../conductors/house-wiring|House Wiring]], section 6). Code: `simulation/grid/Terminals.java`.

---

## 7. Graphical Interface & 32-bit High-Power Protocol

Right-clicking any power converter opens the expanded **$300 \times 208\text{ px}$ Control Dashboard**:

### 7.1 Telemetry Display
* **Input Column (88 px):** Live input voltage ($V$), drawn current ($A$), and instantaneous input power ($W$).
* **System Core Column (92 px):** Core temperature ($^\circ\text{C}$), dynamic conversion efficiency ($\eta$), harmonic distortion (THD), and physical port mapping.
* **Output Column (88 px):** Output EMF voltage ($V$), delivered current ($A$), and active delivered power ($W$).

### 7.2 32-bit Integer Packing (No Power Overflow)
Vanilla Minecraft `PropertyDelegate` synchronizes properties across the network using signed 16-bit `short` primitives (range $-32768 \dots 32767$). In high-power scenarios ($>3276.8\text{ W}$ when scaled by $\times 10$), standard delegates overflow into negative readings (e.g., $+3300\text{ W} \to -3253\text{ W}$).

VoltCraft resolves this by packing all current ($A$) and power ($W$) measurements into pairs of 16-bit words:
* `LOW = value & 0xFFFF`
* `HIGH = (value >> 16) & 0xFFFF`
* Reconstructed on client: `value = (HIGH << 16) | (LOW & 0xFFFF)`
This architecture safely supports multi-megawatt systems ($>2\times 10^8\text{ W}$) with zero overflow.

### 7.3 Topology-Specific Voltage Presets
To prevent accidental misconfiguration of AC inverters or transformers, the standard voltage preset buttons are strictly contextualized:
* **DC-DC Converters (Buck, Boost, Buck-Boost):** Display DC logic presets:
  `[5V]`, `[12V]`, `[24V]`, `[48V]`
* **AC Inverters & Pure Sine Converters:** Presets are omitted to prevent hazardous DC rail voltages on AC appliances; fine-step tuning buttons (`[-10V]`, `[-1V]`, `[+1V]`, `[+10V]`) and direct text entry are provided instead.

## Look

Outlines are in `DeviceOutlines`, models in `DeviceModels`. Strips lead the screws out to the edge of the block.

| Outline | Blocks | Shape |
| --- | --- | --- |
| `BRICK` | buck, boost, buck-boost | flat finned case on a mounting plate |
| `HEAT_SINK` | linear regulator, three rectifiers | finned sink with one chip, four diodes, four transistors or six diodes |
| `TRANSFORMER` | step-down, step-up | closed iron core with two coils of unlike size, which swap places between the two blocks |
| `CONTROLLER`, `CHARGER` | solar controller, battery charger | upright case with fins; low case with a handle and a cord |
| `CANS` | capacitor bank | six cans with two bars |
| `FE_BRIDGE`, `EU_BRIDGE` | energy bridges | case with a lying or a standing coil on top |
