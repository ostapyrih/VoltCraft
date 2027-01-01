# Inverters and converters

## Which one do I need?

| From | To | Take |
|---|---|---|
| battery, 12 to 48 V DC | 230 V AC | an inverter |
| DC, 8 to 60 V | another DC voltage: 5, 12, 24 or 48 V | [[converter_dc]] |
| 230 V AC | 24 V AC | [[transformer_ac]] |
| 24 V AC | 230 V AC | the same [[transformer_ac]] |
| AC | DC | [[rectifier_bridge]] or [[rectifier_active_synchronous]] |
| three phases | 540 V DC | [[rectifier_three_phase]] |
| 230 V AC | FE for other mods | [[converter_eu]] |
| FE of other mods | 230 V AC, up to 3 kW | [[converter_fe]] |

> 230 V through a rectifier becomes about **324 V DC**, the peak of the wave. For a low voltage put a transformer before the rectifier: that gives about 32 V.

## Inverters

![From the left: a battery charger, a solar controller, then the hybrid, grid-tie, pure sine and modified sine inverters](images/converters.png)

| Inverter | Power | Wave | Sockets |
|---|---|---|---|
| [[inverter_modified_sine]] | 1.5 kW | stepped: transformers run hotter, rectifiers give less. The cheap one | 1 |
| [[inverter_pure_sine]] | 5 kW | clean, for everything | 2 |
| [[inverter_hybrid_ess]] | 8 kW | clean; charges the battery while a generator runs, takes over when it stops | 3 |
| [[inverter_grid_tie]] | 6 kW | clean; only helps a line that something else keeps alive | none |

- The fan turns while the inverter runs.
- Battery **+** and **−** on the back, L and N on the left side, sockets on the front.
- It sees by itself whether the battery is 12, 24 or 48 V. Only the [[inverter_grid_tie]] has to be set: right-click it and choose **12V In**, **24V In** or **48V In**.
- An output of 0 W and **OFF** at the top mean that the battery is empty or not connected; the window says which.
- An overloaded inverter switches off within 3 seconds and tries again 10 seconds later. Switch something off, or take a bigger one.
- The [[inverter_grid_tie]] gives nothing on its own. For a house on batteries take the pure sine or the hybrid one.
- Two sources on one line have to run in step. Two that were started apart usually trip when you join them, so start the second one **while it is already connected** to the live line, or keep their lines apart.

### The hybrid charges by itself

Connect the generator to L and N of the [[inverter_hybrid_ess]] and a battery to its back. While the generator runs, the house takes its power from there and **the battery gets what is left over**. You need no separate charger.

- Turn on a kettle and charging slows down, so the generator is not overloaded.
- When the generator stops, the hybrid feeds the house from the battery.
- It charges with up to 100 A, until the battery is full.

@recipe inverter_modified_sine inverter_pure_sine inverter_hybrid_ess

## DC converter

One [[converter_dc]] for everything: it lowers or raises the voltage by itself.

- In at the back, out at the front.
- Right-click to choose 5, 12, 24 or 48 V.
- Takes 8 to 60 V. Gives up to 50 A, but no more than 1200 W: 50 A at 24 V, 25 A at 48 V.

> It does not take the 324 V of a rectifier on 230 V. Use a transformer first.

## Transformer

The [[transformer_ac]] has a 230 V side at the back and a 24 V side in front, and it works **both ways**. Whichever side you feed, the other one gives its voltage.

- It carries up to 5 kW. Only AC goes through: on DC it gives nothing.
- It takes about 50 W even without a load, as a real one does.
- 24 V AC needs ten times the current of 230 V, so use thick cable on that side.
- Never connect 230 V to the 24 V side: it gives nothing and shows **SURGE**.
- It has no protection of its own. Put a [[circuit_breaker]] on the side that feeds it, or a short burns it out.

The [[rectifier_bridge]] and the [[rectifier_three_phase]] up to 32 A, the [[rectifier_active_synchronous]] up to 64 A.

## Clean DC

A rectifier leaves a ripple that sensitive devices do not like. A [[capacitor_bank]] between plus and minus smooths it, and so does a battery on the same wires.

@recipe converter_dc transformer_ac rectifier_bridge capacitor_bank
