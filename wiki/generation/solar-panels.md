# Solar Panels & Photovoltaic Generation

Part of the [[../core-idea|VoltCraft Core Idea & Architecture]] specification.

---

## 1. Photovoltaic Physics & Electrical Characteristics

A solar panel converts radiant electromagnetic energy (photons) directly into electrical current via the photovoltaic effect in semiconductor p-n junctions.

### 1.1 Non-Linear I-V and P-V Curves
$$I(V) = I_{\text{ph}} - I_0 \left[ \exp\left( \frac{q (V + I \cdot R_s)}{n \cdot k_B \cdot T} \right) - 1 \right] - \frac{V + I \cdot R_s}{R_{\text{sh}}}$$
* **Short-Circuit Current ($I_{\text{sc}}$):** Maximum current when output terminals are shorted ($V = 0$). Directly proportional to irradiance $G$.
* **Open-Circuit Voltage ($V_{\text{oc}}$):** Maximum terminal voltage under zero load ($I = 0$).
* **Maximum Power Point (MPP):** $(V_{\text{mp}}, I_{\text{mp}})$ where $P = V \cdot I$ is maximized.

### 1.2 Environmental Irradiance Model
Requires an unobstructed sky view above (`world.isSkyVisible(pos.up())`) and no other solar panel
anywhere above in the same column (a panel shades the ones below it):
* **Celestial Zenith Angle:** Computed from `world.getTimeOfDay()`. Solar noon occurs at tick 6,000 where $\cos(\theta_{\text{zenith}}) = 1.0$.
* **Air Mass Beam Attenuation:** Direct sunlight intensity scales realistically as the sun traverses the horizon.
* **Weather Factors (exact, `SolarPanelType.getWeatherFactor`):**
  - Clear Sky: $1.0\times$.
  - Rain: Thin-Film CdTe $0.40\times$, all others $0.25\times$.
  - Thunderstorm: Thin-Film CdTe $0.20\times$, all others $0.10\times$.
  - Concentrator CPV: **$0.0\times$** in any rain or thunder (direct-beam only).
  - Night: $0.0\text{ W/m}^2$.
* **Temperature Coefficients (exact per type):** Mono PERC $-0.35\%/^\circ\text{C}$,
  Poly $-0.39\%/^\circ\text{C}$, Thin-Film $-0.25\%/^\circ\text{C}$, CPV $-0.15\%/^\circ\text{C}$.

### 1.3 Simulated Curve (`SolarElement`)
* Above the knee: Thevenin line through $V_{\text{oc}}$ and the MPP.
* Below the knee: current source at $I_{\text{sc}}$, so a $12\text{ V}$ battery wired straight to a $40\text{ V}$
  panel gets about $I_{\text{sc}} \times 12\text{ V}$, not the panel's rated power.
* Above $V_{\text{oc}}$: blocking diode, a battery never discharges into the panel.

---

## 2. Solar Panel Technology Matrix

| Solar Panel Type | Block ID | $P_{\text{mp}}$ (STC) | $V_{\text{mp}}$ | $I_{\text{mp}}$ | $V_{\text{oc}}$ | $I_{\text{sc}}$ | $\eta$ / $\gamma_T$ | Highlights |
|---|---|---|---|---|---|---|---|---|
| **Monocrystalline PERC** | `voltcraft:solar_panel_monocrystalline` | 215 W | 40.0 V | 5.375 A | 48.0 V | 5.8 A | 21.5% / $-0.35\%/^\circ\text{C}$ | High efficiency; bypass diode string protection against hot spots |
| **Polycrystalline** | `voltcraft:solar_panel_polycrystalline` | 170 W | 32.0 V | 5.3125 A | 38.5 V | 5.72 A | 17.0% / $-0.39\%/^\circ\text{C}$ | Cost-effective mid-game solar generation |
| **Thin-Film CdTe** | `voltcraft:solar_panel_thin_film` | 150 W | 70.0 V | 2.143 A | 88.0 V | 2.4 A | 15.0% / $-0.25\%/^\circ\text{C}$ | Superior performance in overcast/diffuse lighting & high temperatures |
| **Concentrator CPV** | `voltcraft:solar_panel_concentrator` | 320 W | 50.0 V | 6.4 A | 60.0 V | 6.86 A | 32.0% / $-0.15\%/^\circ\text{C}$ | Multi-junction aerospace cell with Fresnel lens array; requires direct beam (0 output in rain/thunder) |

> A panel block is $1\text{ m}^2$: rated power = $1000\text{ W} \times \eta$.
> Source: `simulation/generation/SolarPanelType.java`. Previous wiki values for Thin-Film
> ($60\text{ V}/4.17\text{ A}/72\text{ V}/4.6\text{ A}$), Poly $I_{\text{sc}} = 10.2\text{ A}$ and
> CPV $V_{\text{oc}}/I_{\text{sc}} = 62\text{ V}/15.5\text{ A}$ were stale and have been corrected.

---

## 3. MPPT Charge Controller (`voltcraft:charge_controller_mppt`)

* **Input Port (Rear / South - Blue `[IN]`):** Connects to solar strings ($15\text{--}150\text{V}$ DC).
* **Output Port (Front / North - Green `[OUT]`):** Connects to battery bank ($12\text{V}$, $24\text{V}$, or $48\text{V}$ nominal).
* **Maximum Output Current:** $60\text{ A}$.
* **Conversion Efficiency:** $98\%$ synchronous buck conversion.
* **Tracking Algorithm:** Perturb & Observe (P&O) in `MPPTLogic`: $0.2\text{ V}$ steps,
  target window $10\text{--}150\text{ V}$, $0.05\text{ W}$ noise deadband, rail-settled gating
  (servo band $+0.5\text{ V}$, demand deadband $\max(2\text{ W}, 5\%)$).
* **3-Stage Battery Charging State Machine (exact thresholds):**
  1. **Bulk:** Constant current injection at maximum available solar power until absorption voltage threshold is reached.
  2. **Absorption:** constant voltage at what the connected pack needs (`StorageBank`): 54.75 V for the 48 V
     $LiFePO_4$ block, 14.4 V for lead-acid. The BMS reports 99.95% charge when it is done.
  3. **Float:** halfway between the pack's resting and charging voltage (13.6 V lead-acid). The sun carries the loads
     and the pack idles; below 99% charge, and every morning, a new cycle starts.
  * Without a readable pack the 12 V lead-acid table applies: 14.4 V / 13.6 V per 12 V.
* **Output drop compensation:** 80% of the drop across the controller's own output resistance. Below 100% it
  converges and never lifts the pack above its limit.
* **CC/CV output regulation:** each tick the staged EMF is $\min(E_{\text{CV}}, V_{\text{bus}} + I R_s)$,
  where $I$ solves $I (V_{\text{bus}} + I R_s) = (P_{\text{sun}} - 2\text{ W}) \cdot \eta$, capped at $60\text{ A}$.
  Output power tracks the sun at any state of charge without pulses. A dead bus ($\le 1\text{ V}$)
  stages the raw target to bootstrap.
* **Sun budget (`SunBudget`, 2027-01-01):** the controller asks for 98.5 % of the peak less its own loss, never the whole peak. If the rail still collapses, it asks 10 % less, waits 600 ticks (longer after each further collapse, up to 12000) and comes back slowly. Before, it asked for the exact peak and went out and on again at sunrise, 0 to 100 W. Panel leakage is 1 % of the short-circuit current in any light (`SolarElement.SHUNT_SHARE`); a fixed 1 kΩ took most of the dawn light.
* **Banks:** the 48 V setting starts at 30 V, so three 12 V packs in series work on it.
* **Poles:** plus in front, minus at the back, as the picture on the panel shows.
* **Available sunlight:** only panels in a closed circuit with the controller's input count; a panel
  on a single wire adds nothing. Several controllers on one array share it: at least an equal split,
  plus what the others leave unused.
* **Backfeed blocking:** a diode in the output blocks a hotter bus. Sustained wrong-bank voltage
  still latches the mismatch trip (debounced).
* **Bank presets & protection:** `[12V Bank]` / `[24V Bank]` / `[48V Bank]` (snap $\le 15\text{ V} \to 12$, $\le 30\text{ V} \to 24$, else $48$).
  Nominal-mismatch ($> 18\text{ V}$ on 12 V bank, outside $18\text{--}36\text{ V}$ on 24 V, $< 36\text{ V}$ on 48 V)
  or live-rail mismatch trips output to $0\text{ A}$. Zero solar ($0\text{ W}$ / $V_{\text{in}} \le 1\text{ V}$)
  yields strictly $0.0\text{ A}$ — no phantom current. Controller housekeeping draw $2\text{ W}$ in Float.

---

## 4. Crafting Recipes

### 4.1 Monocrystalline PERC Solar Panel
```
[ Glass Pane           ] [ Glass Pane           ] [ Glass Pane           ]
[ Photovoltaic Cell    ] [ Photovoltaic Cell    ] [ Photovoltaic Cell    ]
[ Aluminum Ingot       ] [ Bare Copper Wire     ] [ Aluminum Ingot       ]
==> Yields: 1x Monocrystalline PERC Solar Panel (215W)
```

### 4.2 Polycrystalline Solar Panel
```
[ Glass Pane           ] [ Glass Pane           ] [ Glass Pane           ]
[ Photovoltaic Cell    ] [ Photovoltaic Cell    ] [ Photovoltaic Cell    ]
[ Iron Ingot           ] [ Bare Copper Wire     ] [ Iron Ingot           ]
==> Yields: 1x Polycrystalline Solar Panel (170W)
```

### 4.3 Thin-Film CdTe Solar Panel
```
[ Glass Pane           ] [ Glass Pane           ] [ Glass Pane           ]
[ High-Purity Silica   ] [ Lead Ingot           ] [ High-Purity Silica   ]
[ Rubber Sheet         ] [ Bare Copper Wire     ] [ Rubber Sheet         ]
==> Yields: 1x Thin-Film CdTe Solar Panel (150W)
```

### 4.4 Concentrated Photovoltaic Panel (CPV)
```
[ Quartz               ] [ Glowstone Dust       ] [ Quartz               ]
[ Photovoltaic Cell    ] [ Photovoltaic Cell    ] [ Photovoltaic Cell    ]
[ Aluminum Ingot       ] [ Heavy Copper Cable   ] [ Aluminum Ingot       ]
==> Yields: 1x Concentrated Photovoltaic Panel (320W CPV)
```

### 4.5 MPPT Solar Charge Controller
```
[ Aluminum Ingot       ] [ Power MOSFET         ] [ Aluminum Ingot       ]
[ Copper Magnet Wire   ] [ BMS Logic Board      ] [ Schottky Diode       ]
[ Iron Ingot           ] [ Bare Copper Wire     ] [ Iron Ingot           ]
==> Yields: 1x MPPT Solar Charge Controller (60A)
```

## Folding panels

`solar_panel_folding_25`, `_50`, `_100`: monocrystalline cells of 0.12, 0.23 and 0.47 m², laid flat. Two USB ports of 5.1 V from a small converter; the 50 and 100 W ones also have an 18 V lead (`PlugType.SOLAR`). When a port asks for more than the sun gives its voltage sags, and the device takes less (`DeviceElement`).

## Leaning a panel

An empty hand turns `SolarPanelBlock.TILT` through 0°, 22.5° and 45° towards the front of the block. `SolarIrradianceSimulation.beamShare`: the sun moves from east over the zenith to west; the direct part follows the angle to the panel, 12% of a clear sky and all light in rain come from the whole sky. The concentrator takes the direct part only. Flat gives most over a day, for the sun of the game stands overhead at noon.

## Shade

`PanelShade` sends 16 rays from the panel to the sun, up to 32 blocks. The sun moves in the plane of east and west, so a ray stays in its row of blocks. A ray is stopped by the real leaning rectangle of another panel, or by any block that dims light (stone, leaves; not glass). The share that is stopped loses the direct sun and keeps the light of the sky, 12% on a clear day. In rain there are no shadows. Each panel looks again after 40 ticks or when the sun has moved by half a degree.

Two rows that lean 45° east on neighbouring blocks hide 29% of the rear panel when the sun stands at 45°; with one free block between them shade starts only below 29°. Simplified: power falls in proportion to the shaded area. A real module without bypass diodes loses more.
