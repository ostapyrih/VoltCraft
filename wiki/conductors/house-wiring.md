# House Wiring: Thin Wires, Mains Cable, Sockets and Plugs

> **Code source:** `simulation/wire/`, `simulation/grid/WireGraph.java`, `simulation/grid/WireNodes.java`, `block/wiring/`, `item/WireItem.java`, `client/WiringModel.java`, `client/CordRenderer.java`.
> Materials and ratings: [[cables|Cables & Conductor Metallurgy]]. Breakers: [[switchgear|Switchgear]].

## 1. Thin wires
* One item, five insulation colours, chosen by sneaking and clicking into the air. **The colour is only for looks**: a wire goes where it was led, so a whole circuit may be black. The custom is red plus, black minus or L2, brown live or L1, blue neutral, grey L3. Yellow-green is the exception: it is the protective earth and goes to cases and ground rods.
* Colour and size may change along one wire. The joint between two sizes counts as the thinner one, so that one heats and burns first.
* A wire lies on one face of a block space. A face takes six wires of any colours; they do not touch electrically unless the player joins them. Each has a lane number of its own, and each end stores the screw, clamp or lane it was joined to (`WireEnd.to`).
* **A player leads a wire** (`WireLeading`). A click on a terminal fixes the start there, on the screw under the crosshair, and names that screw. A click on the floor or wall next to the end goes on from it; anywhere else it begins a separate wire. A click on another terminal, fixture or wire next to the end fixes it there. Nothing is filled in and nothing joins that was not clicked.
* **Where it lies** (`WireRun.Spot`): straight off the screw, straight on in the same line, and at a turn in the line the player clicked (3, 5, 8, 11 or 13 pixels, clear of other wires). Two wires that meet on different lines are bridged at the edge of the block.
* Without a player (a dispenser, a test) a new wire joins loose ends of its colour, then terminals its colour belongs to.
* On a face with several screws a wire is drawn right up to the one it was led to. When that device goes, the wire keeps a loose end and does not take the next device by itself.
* A click on a wall socket, switch or panel chooses the clamp for a single wire: left half L, right half N. A junction box and three-phase sockets have four from the left: L1, L2, L3, N.
* A whole-block cable on a face with several screws touches all of them: a short circuit, see section 6.
* A wire falls when the wall behind it goes; its neighbours keep a loose end.
* **Uneven blocks:** a wire lies on anything with a surface half as big as the face or a whole edge: stairs, slabs, paths, carpets, chests. It follows the real surface. Torches, fences and plants do not hold it. A click one step up or down lays the riser too (two pieces).
* **Outline:** the server tells the client which end is led (`WireLeadPayload`), and both use the same `WireLeading.plan`, so the outline is exactly what a click lays. Green goes on, white begins a new wire.
* **Through a wall:** `wall_gland` puts a cap on each side of 1 to 4 solid blocks. Each cap is a junction box; the same clamps of both are joined with the resistance of heavy copper, earth included. The caps are placed and removed together.
* **Branches:** a single wire branches anywhere, up to one way per side of its block: click the wire, or click a terminal that already has one. So a battery that feeds an inverter also takes the wires of a charge controller. A mains cable branches only in a junction box or panel.

## 2. Mains cable
* Live, neutral and earth in one sheath; it takes a whole face of a block space.
* Led to an AC device it connects live and neutral at once, whichever of the two screws it touches. A knife switch, breaker, fuse or contactor opens the live; the neutral goes past.
* **Earth:** a yellow-green wire leads from a `ground_rod` to a device, panel or junction box. From there the earth core follows every mains cable, breaker, socket, plug and extension lead; switches and breakers do not cut it. It is traced apart from the circuit and carries no load current. See [[tools/instruments-and-safety|Tools and safety]].

## 3. Fixtures on the wall
Thin blocks. Wires reach them on the same wall only.

| Block | What it does |
| --- | --- |
| `junction_box` | Joins all wires on the same clamp; a mains cable uses L1 and N |
| `light_switch` | Breaks every wire but those on the neutral clamp. The supply is the first connected side in the order down, up, north, south, west, east; for one supply and one lamp it makes no difference |
| `socket_single`, `socket_double` | 230 V outlets |
| `socket_cee_16`, `socket_cee_32` | Red three-phase outlets, 16 and 32 A. Clamps from the left: L1, L2, L3, N |
| `extension_lead_5`, `extension_lead_10` | Four outlets on a cord of 5 or 10 blocks |
| `distribution_panel` | Supply on top, main breaker 32 A; group 1 left, group 2 below, group 3 right, 16 A each. Click a lever. Same trip curve as the circuit breaker |
| `energy_meter` | Supply on top, house on the other edges, neutral goes past. Counts Re(U·I*) from supply to house at the storage time scale; energy fed back is not counted. The total is kept in the item. 1 mΩ. Single phase only. API: `ElectricalGrid.energyMeter` |

## 4. Plugs
* A device with `InputSpec.plug()` has an inlet instead of terminals. Cords are crafted items (`cord_euro`, `cord_schuko`, `cord_cee_16`, `cord_cee_32`, reach 3 blocks): click the device and an outlet in either order. Pulling the cord out gives it back, and it drops when either end is broken (decided 2026-12-24: no automatic cords).
* `plug()` takes any cord for one line; `plug(type, others...)` only the listed ones. The socket stores the type (`cord<N>`); without it, in worlds from before 0.8, the type of the inlet counts.
* Inverters and generators have one to three sockets of their own in the front: a house is not needed to run a kettle.
* The socket stores what is plugged in. The plug falls out when the device is gone or out of reach.
* Four plugs (`PlugType`): flat 2.5 A without earth (2 x 0.75 mm²), common 16 A (3 x 1.5 mm²), red three-phase 16 A (5 x 2.5 mm²) and 32 A (5 x 6 mm²). A plug only goes into its own kind of socket, except that the flat one also fits the common socket. Sockets do not limit the current; breakers and the cord do.
* **USB:** `adapter_usb` sits in any common outlet (socket, extension lead, generator, inverter): 100–250 V AC in, 5.1 V DC 2 A at most out, 82% efficient, 0.1 W idle, ripple 2%. One port. A short switches it off for 2 s, then it tries again. `cord_usb` (0.034 Ω per block and core, reach 3 blocks) joins a device with `plug(PlugType.USB)` to it. An empty hand takes the cable first, then the adapter. Each adapter has grid nodes of its own (`WireNodes.adapter`). Tests: `BatteryChargerGameTests`.
* **Other low voltage** (`PowerAdapter.Kind`): `adapter_dc_9`, `_12`, `_16`, `_18`, `_21`, `_24`, 2 A each, 18–48 W (85–88%, the EU minimum for the size), `adapter_usb_c` 100 W (90%, 0.2 W idle; efficiencies assumed). USB-C gives the highest of 5, 9, 15, 20 V that is not above the nominal voltage of the device, 3 A below 20 V and 5 A at 20 V, and 0 V without a device. `cord_usb_c`: 2 x 0.75 mm², 0.023 Ω per block and core. One `cord_dc` for all six (decided by the user 2027-01-01): 2 x 0.5 mm², 0.034 Ω, 3 A, burns above about 4.4 A. As in life, the round plug fits a wrong adapter too: the player is warned (`Plugs.isWrongVoltage`), too little voltage is a brownout, 1.3 times too much trips the device. All parts are the same but the capacitors: one for 9 V to six for 24 V, so that nobody builds more watts than needed.
* **USB in the wall:** `socket_usb` on 100–250 V AC and `socket_usb_dc` on 9–32 V DC, two ports of 5.1 V, 3 A together. The supply is part of the fixture: its pins are the clamps.
* **Thin cable** `cable_low_voltage`, 2 x 0.5 mm²: plus and minus, 0.034 Ω per block and core, 3 A, burns above about 4.4 A. It goes onto DC terminals only, the mains cable onto AC ones only. `dc_terminal` takes the cord of a round-plug adapter and hands it on to this cable or to single wires. 24 W over ten blocks lose 1.36 V at 12 V and 0.68 V at 24 V. Tests: `LowVoltageGameTests`.
* A device made for a flat plug (`plug(EURO)`) is double insulated: no earth, and water never makes its case live.
* The three-phase generator has a common socket on L1, a red 16 A one and a common one on L3.
* A cord heats like any wire. For long it holds about 6.5, 20, 21 and 40 A; above that it burns: the plug comes out, an extension lead is destroyed.

## 5. In the simulation
Every wire, contact and cord is a branch of the same network as whole-block cables, with half a block of resistance from its middle to each end. Nodes of one block space differ by a Y offset (`WireNodes`). The block entity of `wiring` only stores its wires; it never ticks.

## 6. Short circuits
A short is a load below a tenth of the rated load resistance (`ShortCircuit`). It has to last two ticks, so a breaker in the wire can open first.

| Source | What happens |
| --- | --- |
| Portable and three-phase generator, three-phase rectifier | The output breaker opens; click with an empty hand to close it. The engine keeps running |
| DC-DC converters, MPPT controller, active rectifier | At most twice the rated current, then off; tries again every 2 s |
| Inverters | Trip, try again after 10 s |
| Transformers, bridge rectifier | No protection: up to 15 times the rated current, drawn from the supply too. They burn out and are lost unless a breaker or fuse on the input opens first |
| Lithium packs | The BMS cuts off above three times the rated current and tries again after 10 s |
| Lead-acid, NiMH, NiCd, alkaline | Give all they have; the cable glows or melts |
| Solar panel | Harmless: its short-circuit current is little above the normal one |

The multimeter says "Short circuit". Fire is not simulated.

## 7. Modular panel and comfort (Phase 16)
* **Panel** (`ModularPanelBlock`): 6 or 12 places on two rails. The top rail is one chain for the whole house, the bottom rail three chains (left, below, right). Modules in one chain are in series; a chain without modules is open. Used on an older panel it takes that one's place, and the wires stay. Empty hand: lever; pliers or sneaking: module out.
* **Modules** (`PanelModule`): breakers of 6, 10, 16, 25, 32 and 40 A, curves B and C; residual current 30 and 100 mA; voltage relay. The thermal part is the one of the circuit breaker, counted up to ten times the rating: a real coil opens before more heat gets in.
* **Voltage relay:** opens below 180 V and above 250 V, closes after the voltage was good for 60 s. Limits 80–210 V and 220–300 V, delay 5–600 s. It also waits after it is put in. Needs the neutral. It measures only once the network is solved: for one tick after a rebuild no voltage is known.
* **Selectivity** (`Selectivity`): a device that would open waits up to two ticks while another that it alone feeds is about to open. Holds for circuit breakers, both panels and residual current.
* **Two-way and crossover switch** (`ChangeoverSwitchBlock`): single wires only, each on a named screw. Screws from the left: traveller, common, traveller; and two in, two out.
* **Dimmer:** cuts the start of every half wave (`PhaseCut`), 300 W. At half power the wave is 65% off a sine with a crest factor of 2, so transformers and motors behind it run hot. Overload switches it off.
* **Timer switch:** on between two hours of the world clock, 18:00 to 23:00 at first, also over midnight.
* **Metering socket:** W and kWh of its plug at the storage time scale; `ElectricalGrid.energyMeter` reads it too.
* **Water:** an ordinary fixture that touches water leaks from its most live clamp to its case. Outdoor ones are sealed. Fixtures are not washed away.
* **Loose end:** the bare end of a live single wire or cable shocks who walks into it or clicks it, not who holds a wire or wears gloves.
* The multimeter names the open switch (knife switch, contactor, wall switch, panel) between it and the source.

## Look

Since 2026-12-31 sockets, the light switch, the extension lead and the 12 V terminal are built of parts (`VoltcraftModelGenerator`: `outlet`, `usbSocket`, `threePhaseSocket`, `dcTerminal`, `rocker`): a stepped frame, an insert and a well of eight sides behind a round hole in the picture. Both outlets of a double socket lie 3.5 pixels from the middle. `CordRenderer` draws adapters. Those with USB are white cases with rounded corners and the port in front. Those for 12 and 24 V are upright black bricks with a grey label and a red (12 V) or yellow (24 V) stripe; their cable leaves from below.

**Cords** are one round skin of eight sides along 28 pieces. A cord leaves both plugs straight, hangs down, never sinks into the floor and lies there in a gentle bow. The path is kept for a second, so the floor is not felt for in every frame. Each plug has its own body and a smooth sleeve.

**Plugs and adapters have one size everywhere** (1 cm is about 0.047 blocks): 2.8 pixels across for the common plug, 4.2 and 5.3 for the red ones, whatever socket they are in. The sockets follow the plugs: a well of radius 2.1 pixels in the wall, 1.45 on an extension lead, collars of 2.9 and 3.5. Until 2026-12-31 a plug was drawn to fill its socket and so came out up to twice as large in the wall as on a lead. Do not scale plugs by `outletRadius`; it is for clicks only.

**Laid wires** (`WiringModel`) are octagons, baked into the chunk. Pieces in one line are joined to one, an end that meets another wire goes on to its middle, a free end has cut edges. Outlines and clicks still use the boxes of `WireShapes`.
