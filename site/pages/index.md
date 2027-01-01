# Connect it, step by step

VoltCraft works like real electricity. Current needs a way there **and** a way back, so almost every device takes **two wires**, and each goes to its own screw.

![A room wired from a battery and an inverter through a panel, a switch and sockets](images/house.png)

## What do you want to do?

| I want to… | Go to |
|---|---|
| power something right now | [Generator and a plug](circuits.html#generator-and-a-plug), one cord and no other wires |
| live off the sun | [Solar panel, battery, inverter](circuits.html#sun-battery-and-230-v) |
| get power to every room | [Wiring a house](house.html) |
| find the right screw on a block | [Where the terminals are](terminals.html) |
| understand why nothing works | [It does not work](problems.html) |
| craft something | [All recipes](recipes.html) |

## Five rules that explain most of it

1. **Two wires, always.** Plus and minus, or L and N. With one wire nothing flows.
2. **Direct or alternating.** Panels and batteries give DC: plus and minus. Generators, inverters and wall sockets give AC: L and N. An [inverter](converters.html) turns DC into AC, a rectifier turns AC into DC.
3. **Match the volts.** A 48 V battery needs the controller set to 48 V. The inverter finds out by itself.
4. **Thick wire for big current.** The lower the voltage, the more current the same power takes. See [which wire to take](wires.html#which-wire-to-take).
5. **Ask the multimeter.** Right-click a wire or a device and it says what flows, or [what is wrong](problems.html).

## Your first circuit in creative mode

1. Place a [[battery_block_lifepo4]] and an [[inverter_pure_sine]] with a few blocks between them.
2. Take the [[cable_copper_50]] and click the **+** screw of the battery. Lead the wire along the floor click by click, then click the **+** screw on the back of the inverter.
3. Do the same from **−** to **−**.
4. The inverter now gives 230 V. Join a device to the sockets on its front with a [cord](house.html#cords-and-plugs).

> Hold a wire or the multimeter and look at a block: the name of the screw under the crosshair appears on the screen.

## Clicks worth knowing

| Action | How |
|---|---|
| Lay a wire | click a screw, click along the floor or wall, click the other screw |
| Change the colour of a wire | Shift + right-click in the air |
| Plug a device in | hold a [cord](house.html#cords-and-plugs), click the device, then a socket |
| Pull a cord out | right-click the socket with an empty hand |
| Start a fuel generator | add fuel, then right-click with an empty hand a few times |
| Stop it | Shift + right-click with an empty hand |
| Put batteries into an instrument | hold it, Shift + right-click |
| Set the voltage of a controller | right-click it with an empty hand |
