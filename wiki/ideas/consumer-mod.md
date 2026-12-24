# Idea: a consumer mod for VoltCraft

A separate mod that uses the electricity VoltCraft makes. Not part of VoltCraft and not scheduled. It needs the API of
Phase 9 in the [[../implementation-plan|plan]], and touches VoltCraft only through `com.ostapyrih.voltcraft.api`.
All figures are from real devices or computed from physics.

## Lamps and the electric furnace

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
| One coal in the generator (after Phase 9) | 1.4 kWh | 2.3 | 13 | 2 |
| One coal in the generator (today) | 2.9 kWh | 4.8 | 27 | 4 |

* About 28 panels keep one furnace running through a sunny day. Heat is expensive and light is cheap, as in life.
* The generator gets 1 kg of coal: 27.9 MJ/kg at 18% efficiency (small generators reach 15–20%) is 1.4 kWh,
  or 39 s at full load instead of today's 80 s. Other fuels scale alike.
* The portable generator (1800 W) cannot run the furnace alone; it charges a battery that does.
* Every device uses `ElectricalState`: brownout slows, surge above 1.3 × maximum destroys.

**Checks for the mod**
* the item counts above hold in a GameTest within 10%;
* at 80% voltage the furnace gives 64% of its power (one item in 15.6 s) and the incandescent lamp dims;
* a survival player can go from the first panel to a lit, heated base without the Energy Bridge.

## Motor (needs Phase 11, three-phase version Phase 11b)

* 0.75 kW, 230 V, 4.3 A running and 26 A starting (6 times). Drives a pump or a grinder; which one is open.
* Runs hotter on square and modified sine than on a sine.
* Three-phase motor: starts by itself, runs smoothly, turns backwards when two lines are swapped, does not start with a line missing.
* A breaker survives its start, a fuse of the same rating blows.

## Small devices (need Phase 10)

* Clock with a display on a CR2032: 15 µA, about 600 days.
* Remote sensor with redstone output on a Li-SOCl₂ cell: works in frost where an alkaline cell fails.

## Electronics (need Phase 12)

* Logic controller or computer: resets above 1% ripple, the limit computer power supplies are built to (120 mV on 12 V).
  Fails behind a bare rectifier, works from a battery or behind buck + linear regulator.

## What they are built from

All parts are VoltCraft items or vanilla items.

| Device (phase it needs) | Parts | Missing part |
| --- | --- | --- |
| Incandescent lamp (9) | Glass, charcoal (carbon filament, as in the first lamps), `cable_copper_bare` | — |
| LED lamp (9) | `doped_wafer_p`, `doped_wafer_n`, `silver_nugget`, glass pane | — |
| Electric furnace (9) | `cable_nichrome_heating`, terracotta, iron, `contactor_relay` | — |
| Clock (10) | Quartz, `copper_magnet_wire`, redstone, glass pane | — |
| Remote sensor (10) | `mosfet_power_transistor`, `rubber_sheet`, quartz, redstone | — |
| Motor (11) | `copper_magnet_wire`, `transformer_core_laminated`, iron | — |
| Logic controller (12) | `mosfet_power_transistor`, `silicon_wafer`, gold nugget, `filter_capacitor_electrolytic` | — |

## Textures to draw

16×16, same style as `docs/assets.md`. Descriptions in Ukrainian, as in that brief.

| File | What to draw |
| --- | --- |
| `block/lamp_incandescent.png` | лампа розжарення, вимкнена: скляна колба, темна нитка |
| `block/lamp_incandescent_on.png` | та сама лампа, світить теплим жовтим |
| `block/lamp_led.png` | LED-лампа, вимкнена: біла матова панель |
| `block/lamp_led_on.png` | та сама лампа, світить холодним білим |
| `block/furnace_electric_front.png` | електропіч 3 кВт, вимкнена: дверцята й темна спіраль |
| `block/furnace_electric_front_on.png` | та сама піч, спіраль розжарена помаранчевим |
| `block/furnace_electric_back.png` | задня стінка, клема `L` |
| `block/furnace_electric_left.png` | бік із решіткою |
| `block/furnace_electric_right.png` | бік із решіткою, клема `N` |
| `block/furnace_electric_top.png` | кришка з отворами для тепла |
| `block/furnace_electric_bottom.png` | основа |
