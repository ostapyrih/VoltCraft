# Generators and solar

![Generators, a hand dynamo and solar panels, flat and leaning](images/sources.png)

## Fuel generator

[[generator_portable_inverter]]: 230 V, up to 1800 W. Two sockets on the front, L and N screws on the back.

1. Right-click with fuel. Anything that burns in a furnace will do.
2. Right-click with an **empty hand** to pull the cord. A cold engine catches on pull 2 to 5, a warm one on 1 or 2.
3. Wait a moment until it runs up and gives power.
4. To stop it, Shift + right-click with an empty hand. A stopped engine burns nothing.

One piece of coal lasts about 2 minutes at full load and longer at a small one, but an idling engine burns fuel too. Turn it off when you do not need it.

[[generator_three_phase]] starts the same way and gives 6 kW on three lines. On its front are two common sockets and a red three-phase one in the middle. A piece of coal lasts it about 48 seconds at full load.

[[generator_hand_crank]] gives up to 100 W at 12 V DC while you keep right-clicking it.

@recipe generator_portable_inverter generator_three_phase generator_hand_crank

## Solar panels

A panel is one square metre, and the figures are those of real panels.

| Panel | At best | Works at | Good to know |
|---|---|---|---|
| [[solar_panel_monocrystalline]] | 215 W | 40 V | the usual choice |
| [[solar_panel_polycrystalline]] | 170 W | 32 V | iron instead of aluminium |
| [[solar_panel_thin_film]] | 150 W | 70 V | best in rain: 40% instead of 25% |
| [[solar_panel_concentrator]] | 320 W | 50 V | nothing at all without direct sun |

- It needs **open sky** and no other panel above it.
- Right-click it with an **empty hand** to lean it towards its front: flat, 22° or 45°. The sun rises in the east and passes right overhead, so a flat panel gives the most over a day. One that leans east gives more in the morning, one that leans west more in the evening. The message also shows the light on the panel now, and how much of it is in shade.
- Panels, walls and trees to the east and west **cast shadows**. Leave a gap of one block between rows leaning 45° east or west: then they shade each other only when the sun is low. Flat panels at one height may stand side by side.
- It gives most at noon, less in the morning and evening, nothing at night. In a thunderstorm 10% is left, 20% with the thin film.
- Do not feed devices from a panel directly. Put a controller and a battery between them.

## Folding panels

For the way: folded they take one slot, a click lays them on the ground under the open sky.

![Folding panels charge cells and a power bank over USB](images/portable.png)

| Panel | At noon | Ports |
|---|---|---|
| [[solar_panel_folding_25]] | about 22 W | two USB |
| [[solar_panel_folding_50]] | about 45 W | two USB and a solar lead |
| [[solar_panel_folding_100]] | about 90 W | two USB and a solar lead |

- **USB** charges a phone or a [[power_bank_37]] directly with a [[cord_usb]].
- **The solar lead**, a [[cord_solar]], goes to a [power station](batteries.html#power-stations). The 100 W panel fills the small one in about a day and a half of the game.
- Right-click it to see how much the sun gives and how much is used.

@recipe solar_panel_folding_25 solar_panel_folding_50 solar_panel_folding_100

## Solar controller

The [[charge_controller_mppt]] finds the best working point of the panels and charges the battery the way its kind needs. Near the end the current falls off: that is normal, and the last percent takes longer. It tops the battery up again every morning and whenever it drops below 99%.

- Panels on the **back**, battery on the **front**.
- Right-click it and choose the bank: **12V**, **24V** or **48V**. It starts at 24 V. Three lead-acid blocks in a chain charge on **48V** too.
- Up to 150 V in and 60 A out.
- Only panels count as input. To charge from a generator take the [[battery_charger_mains]].

@recipe solar_panel_monocrystalline solar_panel_polycrystalline charge_controller_mppt
