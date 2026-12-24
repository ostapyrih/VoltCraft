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

## What each part does

| Part | What for |
|---|---|
| [[distribution_panel]] | splits the supply into three groups and switches off the one that is overloaded. Click a lever to switch it by hand |
| [[junction_box]] | the place where a mains cable branches |
| [[light_switch]] | switches everything behind it |
| [[socket_single]], [[socket_double]] | for plugs up to 16 A |
| [[extension_lead_5]], [[extension_lead_10]] | four outlets on a cord. It burns if you draw more than 20 A for long |

@recipe distribution_panel junction_box light_switch socket_single socket_double extension_lead_5

## Plugs

- Shift + right-click a device with an **empty hand** to take its plug.
- Right-click a socket to plug it in. Right-click it again to pull the plug out.
- The cord is 3 blocks long. If it does not reach, use an extension lead.

![Four types of plugs in their sockets](images/plugs.png)

| Plug | Rated | The cord burns above | Fits |
|---|---|---|---|
| Flat, no earth | 2.5 A | 6.5 A | the common socket too |
| Common, with earth | 16 A | 20 A | common sockets |
| Red, three phases | 16 A | 21 A | [[socket_cee_16]] |
| Large red, three phases | 32 A | 40 A | [[socket_cee_32]] |

Now make it safe: [Earth and protection](safety.html).
