# Inverters & DC-AC Conversion

Part of the [[../core-idea|VoltCraft Core Idea & Architecture]] specification.

---

## 1. Principles of Power Inversion

An **Inverter** converts Direct Current (DC) from batteries or solar arrays into Alternating Current (AC) for distribution or driving AC machinery.

### 1.1 AC Phasor Model & Equations
$$V(t) = V_{\text{peak}} \cdot \sin(2\pi f t + \phi) \implies V_{\text{RMS}} = \frac{V_{\text{peak}}}{\sqrt{2}}$$
In the server tick model ($20\text{ ticks/sec}$), AC network solving uses phasor representation:
$$\tilde{V} = V_{\text{RMS}} \angle \theta \qquad \tilde{I} = I_{\text{RMS}} \angle (\theta - \phi)$$
* **Real, Reactive & Apparent Power:**
  $$S = V_{\text{RMS}} \cdot I_{\text{RMS}} \text{ [VA]} \qquad P = S \cdot \cos(\phi) \text{ [W]} \qquad Q = S \cdot \sin(\phi) \text{ [VAR]}$$

---

## 2. Inverter Topologies & Waveform Quality

> **Code source:** `simulation/conversion/InverterType.java` — exact THD / efficiency / power / voltage.
> All four output $230\text{ V}$ nominal. DC input modes with UVLO/OVP are implemented in
> `InverterBlockEntity` (12 V in: UVLO 10 V / OVP 16.5 V; 24 V in: 20 V / 33 V; 48 V in: 40 V / 66 V). All but the grid-tie one take the mode from the voltage that lies on the input for 20 ticks (`findBank`).

| Inverter (code) | Block ID | THD | $\eta$ | Max power | Grid-tie | ATS |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| Modified Sine | `voltcraft:inverter_modified_sine` | $29.0\%$ | $0.90$ | $1500\text{ W}$ | no | no |
| Pure Sine SPWM | `voltcraft:inverter_pure_sine` | $2.5\%$ | $0.96$ | $5000\text{ W}$ | no | no |
| Synchronous Grid-Tie | `voltcraft:inverter_grid_tie` | $2.0\%$ | $0.97$ | $6000\text{ W}$ | **yes** (PLL + 2-tick anti-islanding) | no |
| Hybrid ESS Multi-Mode | `voltcraft:inverter_hybrid_ess` | $2.0\%$ | $0.96$ | $8000\text{ W}$ | **yes** | **yes** ($<10\text{ ms}$ ATS) |

$$\text{THD} = \frac{\sqrt{\sum_{n=2}^\infty V_n^2}}{V_1}$$

```
Square Wave                  Modified Sine Wave           Pure Sine Wave (SPWM)
      +V ┌──────┐                  +V ┌────┐                    +V      _.-''''-._
         │      │                     │    │                          .'          '.
      ───┼──────┼──────      ───┼────┘    └───┼───       ───┼─────/──────────────\──
         │      │                             │  │            │    /                \
      -V └──────┘                  -V         └──┘         -V └───'                  '-
   (THD ~ 48%)                  (THD ~ 29%)                 (THD < 3%)
```

1. **Square Wave:** not in the mod any more (2027-01-01): hardly sold today, and it did the same job as the next one. Its figures stay here as the reference for the waveform.
2. **Modified Sine, the cheap one:** 3-level stepped waveform ($\text{THD} \approx 29\%$). Powers resistive heaters and universal motors safely.
3. **Pure Sine Wave SPWM:** High-frequency SPWM with LC filter ($\text{THD} < 3\%$). Smooth clean sinusoidal wave safe for computers, medical tools, and precision factory machines. Peak efficiency $95\text{--}98\%$.

### 2.1 What the waveform does in the simulation
The solver works with RMS phasors; each AC network also carries a `Waveform` (distortion and crest factor,
peak over RMS). The most distorted source of a network sets it, and transformers pass it on.

| Wave | Crest factor | Rectified bus at 230 V | Transformer losses |
| :--- | :--- | :--- | :--- |
| Square | 1.00 | 228.6 V | about 1.46 times |
| Modified sine | 1.16 | 265.4 V | about 1.17 times |
| Sine | 1.41 | 323.9 V | as rated |

Resistive loads notice nothing, because the RMS voltage is the same. The transformer figure is an estimate
($1 + 2 \cdot \text{THD}^2$).

---

## 3. Operating Modes: Off-Grid, Grid-Tie & Hybrid

| Mode | Function | Synchronization | Anti-Islanding Protection | Application |
| :--- | :--- | :--- | :--- | :--- |
| **Off-Grid (Stand-Alone)** | Voltage Source Generator ($230\text{V} / 50\text{Hz}$) | Master internal clock | Not applicable | Remote outposts and islanded microgrids. |
| **Grid-Tie (Interactive)** | Current Source injecting power into live AC grid | Phase-Locked Loop (PLL) | **Mandatory:** Shuts down in 2 ticks if grid collapses | Rooftop solar grid feed-in without islanding danger. |
| **Hybrid (Multi-Mode / ESS)** | Bi-directional grid-tie + battery backup | Integrated $<10\text{ ms}$ ATS | Automatic transfer disconnect | Mission-critical UPS for computers and reactor loops. |

---

## 4. Inverter Hardware Crafting Recipes

> Exact patterns from `VoltcraftRecipeGenerator` / `src/main/generated/data/voltcraft/recipe/inverter_*.json`.
> Previous wiki patterns (transformer-core/redstone-dust, comparator, steel-sheet variants) were stale.

### 4.1 Modified Sine Wave Inverter (`voltcraft:inverter_modified_sine`)
```
Pattern IMI/LWE/CRN (I = iron ingot, M = MOSFET, L = laminated core,
W = magnet wire, E = capacitor, C = bare Cu, R = repeater, N = insulated Cu):
[ Iron Ingot ] [ Power MOSFET ] [ Iron Ingot ]
[ Laminated Core ] [ Magnet Wire ] [ Capacitor ]
[ Bare Copper Wire ] [ Repeater ] [ Insulated Copper Cable ]
==> Yields: 1x Modified Sine Wave Inverter (1500W)
```

### 4.2 Pure Sine Wave SPWM Inverter (`voltcraft:inverter_pure_sine`)
```
Pattern AMA/BLW/HEN (A = aluminum, M = MOSFET, B = BMS, L = core,
W = magnet wire, H = heavy Cu, E = capacitor, N = insulated Cu):
[ Aluminum Ingot ] [ Power MOSFET ] [ Aluminum Ingot ]
[ BMS Board ] [ Laminated Core ] [ Magnet Wire ]
[ Heavy Copper Cable ] [ Capacitor ] [ Insulated Copper Cable ]
==> Yields: 1x Pure Sine Wave Inverter (5000W)
```

### 4.3 Synchronous Grid-Tie Inverter (`voltcraft:inverter_grid_tie`)
```
Pattern SMS/BLR/HEN (S = silver ingot, M = MOSFET, B = BMS, L = core,
R = contactor relay, H = heavy Cu, E = capacitor, N = insulated Cu):
[ Silver Ingot ] [ Power MOSFET ] [ Silver Ingot ]
[ BMS Board ] [ Laminated Core ] [ Contactor Relay ]
[ Heavy Copper Cable ] [ Capacitor ] [ Insulated Copper Cable ]
==> Yields: 1x Grid-Tie Inverter (6000W)
```

### 4.4 Hybrid ESS Multi-Mode Inverter (`voltcraft:inverter_hybrid_ess`)
```
Pattern GMG/BRB/HLN (G = gold ingot, M = MOSFET, B = BMS, R = contactor,
H = heavy Cu, L = core, N = insulated Cu):
[ Gold Ingot ] [ Power MOSFET ] [ Gold Ingot ]
[ BMS Board ] [ Contactor Relay ] [ BMS Board ]
[ Heavy Copper Cable ] [ Laminated Core ] [ Insulated Copper Cable ]
==> Yields: 1x Hybrid ESS Inverter (8000W)
```

---

## 5. The Hybrid Charges its Battery

Decided 2027-01-01, as real ones of this kind do. Code: `InverterBlockEntity.chargeFromGrid`, `ConverterElement.setCharging`.

* With another source on its AC side it turns round: the output pair takes power from the line, the input pair charges the battery.
* Up to 100 A, efficiency 0.93. Full current, then the full voltage of the pack, then float (`BankView`), with the loss in the battery wires made up for.
* It takes only what the sources have left over (`KernelAttachedBlock.headroomWatts()`): an 1800 W generator stays at its rating, and a kettle switched on pushes the charging back within the next ticks.
* It works with a battery too low for the inverter itself, so an empty one comes back.
* When the grid goes, it feeds the line from the battery again.

## 6. Terminals and Sockets

* **Back:** battery + and −. **Side** (`facing.getClockWise()`): L and N for house wiring. See [[power-converters|Power Converters]], section 6.
* **Front:** sockets for plugs, in parallel with the screws: modified sine 1, pure sine 2, hybrid 3. The grid-tie inverter has none, since it does not run without a grid.

## Look

An upright case with cooling fins behind, a display and a fan in front, and the sockets below. `DeviceOutlines.INVERTER` is the outline, `DeviceModels.inverter` the model.

* **Fan:** `MovingPartsRenderer.Fan` turns it while `InverterBlockEntity.isRunning()`; the server tells the clients only when that changes.
* **Screws** stay behind (battery) and at the right (L, N). Strips lead them out to the edge of the block, 2 to 6 pixels above the ground, where wires end.
* It stands on the floor. On a wall the battery screws would be inside the wall.
