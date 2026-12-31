# Inverters and converters

## Which one do I need?

| From | To | Take |
|---|---|---|
| battery, 12 to 48 V DC | 230 V AC | an inverter |
| higher DC | lower DC, 5 to 48 V | [[converter_dc_buck]] |
| lower DC | higher DC, up to 48 V | [[converter_dc_boost]] |
| DC that goes up and down | steady DC | [[converter_dc_buck_boost]] |
| DC with ripple | very clean DC, up to 5 A | [[regulator_linear_ldo]] |
| 230 V AC | 24 V AC | [[transformer_ac_step_down]] |
| 24 V AC | 230 V AC | [[transformer_ac_step_up]] |
| AC | DC | [[rectifier_bridge]] or [[rectifier_active_synchronous]] |
| three phases | 540 V DC | [[rectifier_three_phase]] |
| 230 V AC | FE for other mods | [[converter_eu]] |
| FE of other mods | 230 V AC, up to 3 kW | [[converter_fe]] |

> 230 V through a rectifier becomes about **324 V DC**, the peak of the wave. For a low voltage put the step-down transformer before the rectifier: that gives about 32 V.

## Inverters

![From the left: a battery charger, a solar controller, then the hybrid, grid-tie, pure sine, modified sine and square wave inverters](images/converters.png)

| Inverter | Power | Wave | Sockets |
|---|---|---|---|
| [[inverter_square_wave]] | 1.5 kW | square: transformers run hotter, rectifiers give less | 1 |
| [[inverter_modified_sine]] | 3 kW | stepped | 2 |
| [[inverter_pure_sine]] | 5 kW | clean, for everything | 2 |
| [[inverter_hybrid_ess]] | 8 kW | clean; waits while a generator runs, takes over when it stops | 3 |
| [[inverter_grid_tie]] | 6 kW | clean; only helps a line that something else keeps alive | none |

- The fan turns while the inverter runs.
- Battery **+** and **−** on the back, L and N on the left side, sockets on the front.
- Right-click and choose **12V In**, **24V In** or **48V In**. It starts at 48 V.
- An overloaded inverter switches off within 3 seconds and tries again 10 seconds later. Switch something off, or take a bigger one.
- The [[inverter_grid_tie]] gives nothing on its own. For a house on batteries take the pure sine or the hybrid one.
- Two sources on one line have to run in step. Two that were started apart usually trip when you join them, so start the second one **while it is already connected** to the live line, or keep their lines apart.

@recipe inverter_square_wave inverter_modified_sine inverter_pure_sine inverter_hybrid_ess

## DC converters

- In at the back, out at the front.
- Right-click to choose 5, 12, 24 or 48 V.
- Buck only lowers, boost only raises. Buck-boost does both.

| Converter | Takes | Gives at most |
|---|---|---|
| [[converter_dc_buck]] | 8 to 60 V | 100 A |
| [[converter_dc_boost]] | 10 to 40 V | 60 A |
| [[converter_dc_buck_boost]] | 8 to 60 V | 40 A |
| [[regulator_linear_ldo]] | 6 to 35 V | 5 A |

> None of them takes the 324 V of a rectifier on 230 V. Use the step-down transformer first.

Transformers carry up to 5 kW, the [[rectifier_bridge]] and the [[rectifier_three_phase]] up to 32 A, the [[rectifier_active_synchronous]] up to 64 A.

## Clean DC

A rectifier leaves a ripple that sensitive devices do not like. A [[capacitor_bank]] between plus and minus smooths it, and so does a battery on the same wires.

@recipe converter_dc_buck converter_dc_boost rectifier_bridge capacitor_bank
