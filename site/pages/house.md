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

![A USB socket, then adapters for 12 V, 24 V, USB and USB-C](images/adapters.png)

They do not go into the wall directly. Click a socket with an adapter, then join the device to the adapter with its cable.

| Adapter | Gives | Cable |
|---|---|---|
| [[adapter_usb]] | 5 V, 2 A | [[cord_usb]] |
| [[adapter_usb_c]] | 5, 9, 15 or 20 V, 100 W at most | [[cord_usb_c]] |
| [[adapter_dc_12]] | 12 V, 2 A | [[cord_dc_12]] |
| [[adapter_dc_24]] | 24 V, 1 A | [[cord_dc_24]] |

- The device picks the voltage of a USB-C charger by itself. With nothing connected the charger gives 0 V.
- A 12 V cord has a metal ring, a 24 V one a yellow ring. One does not fit the adapter of the other.
- To take an adapter out, click it with an empty hand: first comes the cable, then the adapter.

**USB without an adapter.** A [[socket_usb]] goes on the wall and takes a [[cable_mains]], like any socket. It has two ports of 5 V, 3 A together. A [[socket_usb_dc]] does the same from a battery of 12 or 24 V: **+** on the left half, **−** on the right.

**Further than a cord reaches.** Plug the cord of a 12 or 24 V adapter into a [[dc_terminal]] and lead a [[cable_low_voltage]] on from there.

@recipe adapter_usb adapter_usb_c adapter_dc_12 adapter_dc_24 cord_usb cord_usb_c cord_dc_12 cord_dc_24 socket_usb socket_usb_dc dc_terminal cable_low_voltage

Now make it safe: [Earth and protection](safety.html).
