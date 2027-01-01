# Laying wires

A wire goes only where you click and joins only what you click. It never connects by itself to something nearby.

## Lead a wire

1. Hold the wire and click a **screw** of a device. The game says which one: "Wire fixed to + (plus, DC)".
2. Click along the floor or the walls, block by block. Each click adds a piece to the end.
3. Click the screw of the other device. The game says "Connected".

![Wires joined to the screws of a device](images/terminals.png)

While you hold a wire, an outline shows the piece you would lay: **green** goes on from your wire, **white** begins a new one.

![A wire led up the stairs, with the outline of the next piece](images/stairs.png)

- **Stairs and slabs:** click step after step. The wire follows the step by itself, up or down one block at a time, and that takes two pieces.
- **Through a wall:** use a [[wall_gland]]. See [Through a wall](house.html#through-a-wall).
- **Go on later:** click the loose end of the wire, then the next block.
- **Branch:** click the middle of a wire, or a screw that already has one, and lead the new wire away.
- **Change the size on the way:** take another wire and go on from the end. The thinner part gets hot first.
- **Six wires** fit side by side on one face of a block. They do not touch each other. A mains cable needs that face for itself.
- **Cut or join an end:** right-click it with the [[wire_stripper_pliers]].

## Colours

The colour is only for you. A whole circuit may be black. The usual choice, as in real life:

| Colour | Usual for |
|---|---|
| red | plus |
| black | minus, or L2 |
| brown | L, or L1 |
| blue | N |
| grey | L3 |
| **yellow-green** | **earth only.** This one is different: it joins earth and nothing else |

## Which wire to take

| Wire | Lasting current | At 12 V | At 48 V | At 230 V | Take it for |
|---|---|---|---|---|---|
| [[cable_low_voltage]] | 3 A | 36 W | – | – | small things on 5 to 24 V |
| [[cable_mains]] | 25 A | – | – | 5.7 kW | sockets and lights in the house |
| [[cable_copper_insulated]] | 32 A | 380 W | 1.5 kW | 7.3 kW | solar panels, small batteries, three phases |
| [[cable_copper_heavy]] | 100 A | 1.2 kW | 4.8 kW | 23 kW | a battery to an inverter of up to 4 kW at 48 V |
| [[cable_copper_50]] | 200 A | 2.4 kW | 9.6 kW | 46 kW | a battery to an inverter of 5 or 8 kW at 48 V |

The number in the name is the copper inside, in mm². More copper carries more current and stays cooler. The same figures are on every wire: point at it in the inventory.

- **From battery to inverter** work out the current: watts divided by volts, and a tenth more. 5 kW from 48 V is about 115 A, 8 kW about 180 A: both need 50 mm². 1.5 kW from 24 V is about 70 A: 16 mm² is enough.
- **In the house** take the mains cable. It holds L, N and earth in one.
- **For small things on 5 to 24 V** take the low-voltage cable. It holds plus and minus. Over 10 blocks 24 W lose 11% at 12 V, but only 3% at 24 V.
- A wire that carries about a fifth more than its figure heats up and burns through. Look at it with the [[thermal_imaging_camera]].
- A long thin wire loses voltage on the way. Keep the low-voltage side short.

@recipe cable_copper_bare cable_copper_insulated cable_copper_heavy cable_copper_50 cable_mains cable_low_voltage

## Mains cable

- One cable carries both L and N, so you lead **one** cable instead of two wires.
- It goes only onto AC: the L and N screws, a wall socket, a switch, a junction box or a panel.
- It branches only in a [[junction_box]] or a [[distribution_panel]].

## Two wires that are not for power

[[cable_steel_fence]] and [[cable_nichrome_heating]] are bare. They fill a whole block and join **everything** they touch on all six sides.

- **[[cable_steel_fence]]:** put it round a field and join it to a live screw. It shocks and pushes back whoever touches it.
- **[[cable_nichrome_heating]]:** gets hot under current, up to 8 A. It melts snow and ice within 2 blocks and burns on touch.

> A bare wire against a side with two screws joins both of them. That is a short circuit. Use copper wires there.

They give a shock when live. See [Earth and protection](safety.html).

@recipe cable_steel_fence cable_nichrome_heating
