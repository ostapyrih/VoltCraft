# Wiring a house

One [[cable_mains]] does the whole job: it holds L, N and earth.

![A room wired through a panel, a switch and sockets](images/house.png)

## From the source to the socket

```flow
inverter_pure_sine ; out=cable @left side, L and N ; note=Or a generator, L and N on its back
distribution_panel ; in=cable @top edge ; out=cable @left, bottom or right ; note=Main breaker 32 A, three groups of 16 A
light_switch ; in=cable @any edge ; out=cable @any other edge ; note=Leave it out for sockets that are always on
socket_double ; in=cable @any edge ; out=plug ; note=230 V, 16 A
!Any device with a plug ; in=plug
```

1. Click the **L** or **N** screw of the inverter with the mains cable. Either will do, the cable takes both.
2. Lead it along the floor and up the wall, then click the **top edge** of the panel.
3. Start a new cable at the left, lower or right edge of the panel. Each is a group with its own breaker.
4. Lead it to a switch, a socket or a junction box and click that.
5. To go on to the next socket, start at another edge of this one.

> A small house needs no panel: one cable from the inverter to a socket already works. The panel saves the cable when somebody plugs in too much.

## Through a wall

The panel can hang outside and the sockets inside, with no hole in the wall.

1. Take a [[wall_gland]] and click the wall. The other side appears by itself.
2. Lead a cable to it on one side and go on from it on the other. All wires go through: L, N, all three phases and earth.

![Outside: a panel and a cable that goes into the wall](images/gland-outside.png)

![Inside: the same cable goes on to a socket](images/gland-inside.png)

- The wall may be up to **4 blocks** thick, of solid blocks, with free space behind it.
- It is a junction box too, so a mains cable may branch there.
- Break one side and both come off. You get one item back.

@recipe wall_gland

## What each part does

| Part | What for |
|---|---|
| [[distribution_panel]] | splits the supply into three groups and switches off the one that is overloaded. Click a lever to switch it by hand |
| [[energy_meter]] | goes before the panel and counts the kWh. Supply on top, the house on any other edge. Right-click it to read what is used now |
| [[junction_box]] | the place where a mains cable branches |
| [[wall_gland]] | takes cables through a wall |
| [[light_switch]] | switches everything behind it |
| [[socket_single]], [[socket_double]] | for plugs up to 16 A |
| [[extension_lead_5]], [[extension_lead_10]] | four outlets on a cord. It burns if you draw more than 20 A for long |

@recipe distribution_panel energy_meter junction_box light_switch socket_single socket_double extension_lead_5

## A panel with modules

A [[modular_panel_6]] or [[modular_panel_12]] takes the parts you choose, so every group gets the breaker its cable needs.

![A panel with a voltage relay, two residual-current modules and breakers; one breaker is off](images/panel.png)

1. Click the wall with the panel. Click an **old panel** with it to take its place: the cables stay on and you get the old one back. A panel of 12 also replaces one of 6 and keeps its modules.
2. Click a free place with a module. The **top rail** is for the whole house, the **bottom rail** has the three groups. The arrows on the panel show their cables: **1** leaves on the left, **2** below, **3** on the right.
3. Click a lever to switch it, or to close it after a fault. [[wire_stripper_pliers|Pliers]] take a module out.

> A group with no module is **open**, and so is the whole house while the top rail is empty. Put at least one module on top and one in each group you use.

| Module | Opens | For |
|---|---|---|
| [[panel_module_b16|B6 to B40]] | at 3 to 5 times its rating at once, slowly above its rating | cables, lamps, heaters |
| [[panel_module_c16|C6 to C40]] | at 5 to 10 times its rating at once | motors: a B breaker opens when a motor starts, a C one does not |
| [[panel_module_residual_30]] | when 30 mA leak through somebody | a group with wet places |
| [[panel_module_residual_100]] | when 100 mA leak | the whole house |
| [[panel_module_voltage_relay]] | below 180 V and above 250 V. Closes again by itself after 60 s | the whole house |

- **Two modules in one group** follow each other on the same cable, they do not make two lines. Use the second place to add a residual-current module to the breaker. For more than three lines, feed a second panel from one of the groups.
- Choose a breaker for the cable, not for the device: 16 A for a group of sockets.
- Residual-current modules and the relay do not stop too much current. Put a breaker beside them.
- Click the **relay** to change its limits and its delay. It shows the voltage, or the seconds left in red.
- Only the breaker **nearest** to a short circuit opens. The other rooms keep their light.
- Put a breaker module into the crafting grid alone to get the next rating: B6, C6, B10, C10 and so on.

@recipe modular_panel_6 modular_panel_12 panel_module_b6 panel_module_c6 panel_module_b10 panel_module_residual_30 panel_module_residual_100 panel_module_voltage_relay

## More ways to switch

![A two-way switch, a crossover switch, a dimmer and a timer switch](images/switches.png)

**One lamp from two places** takes two [[switch_two_way|two-way switches]] and single wires. Look at a screw to read its name.

1. Lead L to the **middle** screw of the first switch.
2. Join the two outer screws of the first switch to the two outer screws of the second one.
3. Lead a wire from the **middle** screw of the second switch to the lamp. N goes to the lamp directly.

For a third place put a [[switch_crossover]] into the two wires between them: two screws on the left, two on the right.

- A [[dimmer]] is for lamps, 300 W at most. Click its top for more light, its bottom for less, its middle for on and off. Transformers and motors run hot behind it.
- A [[timer_switch]] is on between two hours of the day, up to 16 A. Click its window to set them, its key to switch by hand.

@recipe switch_two_way switch_crossover dimmer timer_switch

## Sockets for more

![A common socket, an outdoor box, an outdoor socket and a metering socket](images/sockets-more.png)

- A [[socket_meter]] shows the watts and kWh of whatever is plugged in. Click its window to start from zero.
- Next to water an ordinary socket, switch or box **leaks** and can shock you. Use a [[socket_outdoor]] and a [[junction_box_outdoor]] there.

@recipe socket_meter socket_outdoor junction_box_outdoor

## Cords and plugs

Devices come without a cord. Craft one, and the one you use is the one you get.

- Hold the cord, right-click the device, then a socket. The other order works too.
- Right-click the socket with an **empty hand** to pull the cord out, or Shift + right-click the device. You get it back.
- It reaches 3 blocks. For more use an extension lead, which has a cord of its own: Shift + right-click it to take the plug.
- Some devices accept only one type of cord. Shift + right-click the device with an empty hand to read which.

> A thin cord fits many devices, but a kettle burns it within three minutes. It also has no earth, so a wet metal case can shock you.

![Four types of plugs in their sockets](images/plugs.png)

| Cord | Rated | Burns above | Fits |
|---|---|---|---|
| [[cord_euro]], no earth | 2.5 A | 6.5 A | the common socket too |
| [[cord_schuko]], with earth | 16 A | 20 A | common sockets |
| [[cord_cee_16]] | 16 A | 21 A | [[socket_cee_16]] |
| [[cord_cee_32]] | 32 A | 40 A | [[socket_cee_32]] |

@recipe cord_euro cord_schuko cord_cee_16 cord_cee_32

## Small devices on 5 to 24 V

![Adapters for 9 to 24 V, with the voltage on the label](images/adapters.png)

They do not go into the wall directly. Click a socket with an adapter, then join the device to the adapter with its cable.

| Adapter | Gives | Cable |
|---|---|---|
| [[adapter_usb]] | 5 V, 2 A | [[cord_usb]] |
| [[adapter_usb_c]] | 5, 9, 15 or 20 V, 100 W at most | [[cord_usb_c]] |
| [[adapter_dc_9]] | 9 V, 2 A: 18 W | [[cord_dc]] |
| [[adapter_dc_12]] | 12 V, 2 A: 24 W | [[cord_dc]] |
| [[adapter_dc_16]] | 16 V, 2 A: 32 W | [[cord_dc]] |
| [[adapter_dc_18]] | 18 V, 2 A: 36 W | [[cord_dc]] |
| [[adapter_dc_21]] | 21 V, 2 A: 42 W | [[cord_dc]] |
| [[adapter_dc_24]] | 24 V, 2 A: 48 W | [[cord_dc]] |

- The device picks the voltage of a USB-C charger by itself. With nothing connected the charger gives 0 V.
- One round cord, up to 3 A, fits every adapter from 9 to 24 V. So read the number on the adapter and take the one your device is made for.
- With the wrong one the game warns you. Too few volts and the device does not start; far too many and its protection switches it off.
- Each step up costs one more capacitor: one for 9 V, six for 24 V. So do not build a bigger adapter than you need.
- To take an adapter out, click it with an empty hand: first comes the cable, then the adapter.

**USB without an adapter.** A [[socket_usb]] goes on the wall and takes a [[cable_mains]], like any socket. It has two ports of 5 V, 3 A together. A [[socket_usb_dc]] does the same from a battery of 12 or 24 V: **+** on the left half, **−** on the right.

**Further than a cord reaches.** Plug the cord of such an adapter into a [[dc_terminal]] and lead a [[cable_low_voltage]] on from there.

@recipe adapter_usb adapter_usb_c adapter_dc_9 adapter_dc_12 adapter_dc_16 adapter_dc_18 adapter_dc_21 adapter_dc_24 cord_usb cord_usb_c cord_dc socket_usb socket_usb_dc dc_terminal cable_low_voltage

Now make it safe: [Earth and protection](safety.html).
