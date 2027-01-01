# Cables & Conductor Materials

Part of the [[../core-idea|VoltCraft Core Idea & Architecture]] specification.

---

## 1. Conductor Physics & Mathematical Model

All conductors (cables, wires, busbars) in VoltCraft are passive topological connections within an `ElectricalGrid`. Rather than ticking individual blocks, conductor properties are compiled into the grid's admittance matrix.

### 1.1 DC Resistance of a Conductor Segment
For a cable segment of length $L$ (meters / blocks) and effective cross-sectional area $A$ ($\text{m}^2$):
$$R_0 = \rho \cdot \frac{L}{A}$$
Where:
* $\rho$ is the material resistivity at reference temperature $T_0 = 20^\circ\text{C}$ ($293.15\text{ K}$) in $\Omega \cdot \text{m}$.
* $A$ is the cross-sectional area. Standard thin wire is modeled at $A = 2.5\text{ mm}^2 = 2.5 \times 10^{-6}\text{ m}^2$, heavy industrial cable at $A = 16\text{ mm}^2$, and heavy busbars at $A = 100\text{ mm}^2$.

### 1.2 Temperature Dependence
Resistance increases dynamically with temperature according to the linear temperature coefficient of resistance $\alpha$:
$$R(T) = R_0 \cdot \left[1 + \alpha (T - T_0)\right]$$
* High-current loads generate heat, raising $T$, which raises $R$, creating a positive thermal feedback loop unless dissipation cools the conductor.
* Certain materials (like Carbon/Graphite) feature a negative temperature coefficient ($\alpha < 0$), decreasing resistance as they heat.

### 1.3 Joule Heating & Thermal Equilibrium
Power dissipated as heat across a wire segment carrying current $I$:
$$P_{\text{loss}} = I^2 \cdot R(T)$$
Thermal accumulation per tick $\Delta t$ ($0.05\text{ s}$):
$$\Delta Q = P_{\text{loss}} \cdot \Delta t - h \cdot S \cdot (T - T_{\text{ambient}}) \cdot \Delta t$$
$$\Delta T = \frac{\Delta Q}{m \cdot c_p}$$
Where:
* $h$: Convective cooling coefficient (higher in water or windy rain; zero in vacuum).
* $S$: Surface area of the cable exposed to air.
* $m$: Mass of the wire segment ($m = \text{volume} \cdot \text{density} = L \cdot A \cdot d$).
* $c_p$: Specific heat capacity of the conductor metal ($\text{J} / (\text{kg}\cdot\text{K})$).

---

## 2. Materials & Conductivity Matrix

> **Code source:** `block/cable/ConductorType.java`, `simulation/solver/ThermalEquilibrium.java`.
> Per-block resistance/thermal values below are the exact enum constants. Grid MNA stamping uses
> $R(T) = R_0 \cdot [1 + \alpha (T - T_0)]$ with $T_0 = 20^\circ\text{C}$.
> $R_0$ is the resistance of **one block-length segment** ($\Omega$/block), not $\rho \cdot L/A$.
> A line of N cables has the resistance of N blocks: cable to cable is one block, cable to device half a block.
> At a joint of two gauges the resistance is the average, and the cable with the lower ampacity burns.

### 2.0 Bare cables and thin wires

* **Bare** (`CableBlock`: electric fence wire, heating wire): a whole block, joins everything that touches it on all six sides.
* **Thin wires** (`WireItem`, block `wiring`): copper of 2.5, 16 and 50 mm², the mains cable and the low-voltage cable. Laid on a wall, floor or ceiling; up to four in one block, one lane per colour. See [[house-wiring|House Wiring]].
* **Parts only**: bare copper wire and gold contact wire cannot be laid. Switchgear and batteries count as 50 mm² inside.

| Material | Identifier | $R_0$ ($\Omega$/block) | Temp Coeff $\alpha$ ($1/\text{K}$) | Rated $I_{\text{max}}$ | Insulation limit | Metal melt | Insulated | Shock hazard |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Copper (Insulated)**| `voltcraft:cable_copper_insulated` | $0.0068$ | $+0.00393$ | $32\text{ A}$ | $120^\circ\text{C}$ | $1085^\circ\text{C}$ | yes | no |
| **Copper 16 mm²** | `voltcraft:cable_copper_heavy` | $0.0011$ | $+0.00393$ | $100\text{ A}$, burns above 119 | $120^\circ\text{C}$ | $1085^\circ\text{C}$ | yes | no |
| **Copper 50 mm²** | `voltcraft:cable_copper_50` | $0.00034$ | $+0.00393$ | $200\text{ A}$, burns above 238 | $120^\circ\text{C}$ | $1085^\circ\text{C}$ | yes | no |
| **Mains cable, per core** | `voltcraft:cable_mains` | $0.0068$ | $+0.00393$ | $25\text{ A}$ | $90^\circ\text{C}$ | $1085^\circ\text{C}$ | yes | no |
| **Cord of a device or extension lead** | not an item | $0.0172$ | $+0.00393$ | $13\text{ A}$ | $90^\circ\text{C}$ | $1085^\circ\text{C}$ | yes | no |
| **Iron / Steel** | `voltcraft:cable_steel_fence` | $0.0388$ | $+0.00500$ | $16\text{ A}$ | $1538^\circ\text{C}$ (bare) | $1538^\circ\text{C}$ | no | **yes** |
| **Nichrome** | `voltcraft:cable_nichrome_heating` | $0.7333$ | $+0.00040$ | $8\text{ A}$ | $1400^\circ\text{C}$ (bare) | $1400^\circ\text{C}$ | no | **yes** |

Thermal model per type (`heatCapacity`, `coolingRate`): 2.5 mm² (9.5, 0.14), 16 mm² (58, 0.217), 50 mm² (180, 0.268),
steel (11.0, 0.20), nichrome (5.7, 0.10). Heat capacity is that of the copper, 385 J/(kg·K).

> **Design-only (not in code):** `voltcraft:fuse_cartridge_*` ($10\text{--}64\text{ A}$) fuse items,
> graphite/carbon resistor blocks with negative $\alpha$,
> contact-shock damage ($V/25$ hearts) and arc-to-damp-block behavior are **spec text only**.
> Implemented: a cable breaks at its insulation limit or metal melting point, whichever is lower (insulated 32 A copper fails above about 38 A continuous); uninsulated types flag
> `shockHazard = true`.

---

## 3. Cable Crafting Recipes

> Generated by `client/VoltcraftRecipeGenerator.java` → `src/main/generated/data/voltcraft/recipe/*.json`.
> Counts below are the exact `result.count` values in code.

### 3.1 Bare Copper Wire (`voltcraft:cable_copper_bare`)
```
[ Copper Ingot ] [ Copper Ingot ] [ Copper Ingot ]
==> Yields: 6x Bare Copper Wire (single-row `CCC`)
```

### 3.2 Copper Wire 2.5 mm² (`voltcraft:cable_copper_insulated`)
```
[ Rubber Sheet     ] [ Rubber Sheet     ] [ Rubber Sheet     ]
[ Bare Copper Wire ] [ Bare Copper Wire ] [ Bare Copper Wire ]
[ Rubber Sheet     ] [ Rubber Sheet     ] [ Rubber Sheet     ]
==> Yields: 6x Copper Wire 2.5 mm²
```

### 3.3 Copper Wire 16 mm² (`voltcraft:cable_copper_heavy`)
```
[ Bare Copper Wire ] x3
[ Bare Copper Wire ] x3
[ Rubber Sheet     ] x3
==> Yields: 2x Copper Wire 16 mm²   (1.5 ingots each: six times the copper of 2.5 mm²)
```

### 3.4 Copper Wire 50 mm² (`voltcraft:cable_copper_50`)
```
[ Copper Wire 16 mm² ] x3
[ Rubber Sheet       ] x3
==> Yields: 1x Copper Wire 50 mm²
```

### 3.5 Gold Contact Wire, a part (`voltcraft:cable_gold_bus`)
```
[ Gold Ingot   ] [ Gold Ingot   ] [ Gold Ingot   ]
[ Rubber Sheet ] [ Glass Pane   ] [ Rubber Sheet ]
==> Yields: 8x Gold Contact Wire
```

### 3.6 Electric Fence Wire (`voltcraft:cable_steel_fence`)
```
[ Iron Nugget ] [ Iron Ingot  ] [ Iron Nugget ]
[ Iron Ingot  ] [ Zinc Ingot  ] [ Iron Ingot  ]
[ Iron Nugget ] [ Iron Ingot  ] [ Iron Nugget ]
==> Yields: 12x Electric Fence Wire
```

### 3.7 Heating Wire (`voltcraft:cable_nichrome_heating`)
* At its rated 8 A it reaches several hundred degrees: burns on touch (above 70 °C) and thaws snow and ice within 2 blocks (above 100 °C).
```
[ Clay Ball      ] [ Nichrome Ingot ] [ Clay Ball      ]
[ Nichrome Ingot ] [ Terracotta     ] [ Nichrome Ingot ]
[ Clay Ball      ] [ Nichrome Ingot ] [ Clay Ball      ]
==> Yields: 8x Heating Wire
```
