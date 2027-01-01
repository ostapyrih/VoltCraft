# VoltCraft API

For mods that use, make or measure VoltCraft's electricity. You describe a device in volts and watts;
VoltCraft wires it, calculates the circuit and tells you every tick what arrived.

* Everything is in `com.ostapyrih.voltcraft.api`. Classes outside it may change in any version.
* API version 1.8.0. Within one major version, code compiled against it keeps working (one exception: 1.8.0 replaced `DC_12` and `DC_24`).
* A complete example mod is in [`src/example`](../src/example/java/com/example/appliances): lamp, heater, computer,
  phone with a dock, generators, a power supply and a flashlight. It is compiled against the API alone.

## Setup

Take both jars from a release, or build them with `./gradlew assemble`, and put them in `libs/`:

```groovy
dependencies {
    compileOnly files('libs/voltcraft-api-1.8.0.jar')                 // compile against the API only
    runtimeOnly files('libs/voltcraft-neoforge-1.21.1-0.13.2.jar')       // the mod itself, for runClient and tests
}
```

Do not put either jar inside your own. In `neoforge.mods.toml`:

```toml
[[dependencies.yourmod]]
modId = "voltcraft"
type = "required"        # or "optional", see below
versionRange = "[0.9,)"
ordering = "AFTER"
side = "BOTH"
```

## A device

Extend `ElectricalBlockEntity` and describe the ports. It joins and leaves the grid by itself. Terminals follow the
block's `facing` property; a block without one faces north.

```java
public class HeaterBlockEntity extends ElectricalBlockEntity {
    private boolean on = true;

    public HeaterBlockEntity(BlockPos pos, BlockState state) {
        super(MyMod.HEATER_ENTITY.get(), pos, state);
    }

    @Override
    protected void describe(ElectricalDevice.Builder device) {
        device.input(InputSpec.resistive(230, () -> on ? 3000 : 0).ac()
            .terminals(RelativeSide.LEFT, RelativeSide.RIGHT));
    }

    @Override
    protected void electricalTick() {
        PortReading in = getElectricalDevice().input().reading();
        if (in.isPowered()) {
            heat(VoltcraftApi.wattHoursPerTick(in.watts()));
        }
    }
}
```

If your block entity already extends something else, build the device with `VoltcraftApi.device(this)`, implement
`ElectricalDeviceHost`, and call `attach()` from `onLoad`, `detach()` from `setRemoved`, `save` and `load` with the NBT.

### Kinds of load

| | Stays constant | For |
| --- | --- | --- |
| `InputSpec.resistive(volts, watts)` | resistance; at 80% voltage it gives 64% of its power | heaters, filament lamps |
| `InputSpec.constantPower(volts, watts)` | power; less voltage means more current | computers, anything with a switching supply |
| `InputSpec.constantCurrent(volts, amps)` | current | LED drivers, chargers |

The demand is asked every tick. Return 0 when the device is off. The permitted voltage is 85–110% of nominal unless
you set `range(min, max)`. `dc()` and `ac()` restrict the kind of current; without them both work.

### Three phases

```java
device.input(InputSpec.constantPower(230, () -> 4000)       // volts from line to neutral, watts of all lines together
    .threePhase(RelativeSide.BACK, RelativeSide.LEFT, RelativeSide.RIGHT, RelativeSide.FRONT));  // L1, L2, L3, N
```

`input().lines()` reads each line, `input().phaseOrder()` says which way a motor turns: `FORWARD`, `REVERSE` after two
lines were swapped, or `NONE` when one is missing. The neutral may stay unconnected. A missing line is a `BROWNOUT`.
`OutputSpec.threePhase` makes a source; its volts and amps are those of one line.

### A mains plug

```java
device.input(InputSpec.constantPower(230, () -> watts).plug());   // no terminals on the sides
```

The device gets an inlet. The player crafts a cord, clicks the device and then a wall socket or an extension lead up to three
blocks away. VoltCraft draws the cord and remembers the socket; you store nothing. Without a cord the port reads `NO_POWER`.
Before 1.5.0 every device came with its cord; now the player needs one.

You decide which cords fit:

```java
.plug()                                       // any cord for one line: a thin one may burn, and has no earth
.plug(PlugType.SCHUKO)                        // only this one
.plug(PlugType.SCHUKO, PlugType.EURO)         // this one, or these as well (since 1.5.0)
.plug(PlugType.USB)                           // 5 V DC from a USB adapter (since 1.7.0)
.plug(PlugType.USB_C, PlugType.USB)           // the nominal voltage from a USB-C charger, 5 V from a simple one (since 1.7.0)
.plug(PlugType.DC)                            // 9, 12, 16, 18, 21 or 24 V DC from an adapter (since 1.8.0)
.plug(PlugType.SOLAR)                         // whatever a solar panel or a battery gives (since 1.7.0)
```

A device refuses any other cord and tells the player which it needs. The first type is that of the inlet: with `EURO` the
device is double insulated. All types of one device must have the same number of lines. A cord goes only into a socket made for it:

| Type | Rated | Cord burns above | For |
|---|---|---|---|
| `EURO` | 2.5 A, 230 V | 6.5 A | double-insulated devices: chargers, lamps, radios. No earth, and water never makes the case live |
| `SCHUKO` | 16 A, 230 V | 20 A | computers, kettles, heaters |
| `CEE_16` | 3 x 16 A, 400 V | 21 A | machines up to 11 kW |
| `CEE_32` | 3 x 32 A, 400 V | 40 A | machines up to 22 kW |
| `USB` | 3 A, 5 V DC | 4.4 A | phones, small chargers, lamps |
| `USB_C` | 5 A, 5 to 20 V DC | 6.5 A | laptops, fast charging |
| `DC` | 3 A, 9 to 24 V DC | 4.4 A | routers, light strips, tool chargers, soldering irons |
| `SOLAR` | 15 A, up to 150 V DC | 20 A | inputs for panels; the source sets the voltage, so give a wide range |

A flat plug also fits the common socket. With a red `CEE` cord the device takes three phases, with the demand and readings
described above.

```java
device.input(InputSpec.constantPower(230, () -> 30).plug(PlugType.EURO));
device.input(InputSpec.constantPower(230, () -> 4000).plug(PlugType.CEE_16));   // 4 kW from three lines
```

**Low voltage (since 1.7.0).** The player puts a USB adapter into a 230 V outlet and joins your device to it with a USB cable.
You store nothing here either:

```java
device.input(InputSpec.constantPower(5.0, () -> watts).range(4.2, 5.6).plug(PlugType.USB));
```

* The adapter gives 5.1 V and 2 A at most. Ask for 8.5 W or less: the cable takes its share, 0.07 ohm per block for both
  cores. Above that the voltage falls, and after a short circuit the adapter switches off and tries again every 2 seconds.
* A USB or USB-C device is a good guest: when its supply sags to the lower end of your range, VoltCraft takes less power
  for it instead of letting it flicker. So a phone on a small solar panel charges slowly. Read `watts()` for what it got.
* Give a range: at the end of a long cable about 4.6 V arrive.
* **Round plug (since 1.8.0, in place of `DC_12` and `DC_24`):** adapters for 9, 12, 16, 18, 21 and 24 V, 2 A each, so 18 to
  48 W. Make the nominal voltage of your input one of these and ask for what 2 A can give. All share one cord, so the player
  may take the wrong adapter: VoltCraft warns them, and your input reads `BROWNOUT`, `OVERVOLTAGE` or `SURGE` by its range.
  Above 1.3 times the top of the range an electronic load trips. Such a device can also be made for a wire instead: leave `plug` out and the player joins the thin two-core cable to its terminals.
* **USB-C:** the nominal voltage of your input is what the device asks the charger for. It must be 5, 9, 15 or 20 V. The
  charger gives 3 A up to 15 V and 5 A at 20 V, 100 W at most. To run on a simple 5 V adapter too, name both plugs, give a
  range from 4.4 V and take less power there:

```java
device.input(InputSpec.constantPower(20.0, () -> reading().volts() > 15.0 ? 60.0 : 8.0)
    .range(4.4, 21.0).plug(PlugType.USB_C, PlugType.USB));
```

* These plugs are DC and those of the mains AC, so one input takes either low-voltage or mains cords, not both.
* Since 1.7.0 there are DC plugs in `PlugType`. Use `isDc()` instead of listing the types.

The cord enters the middle of the side nearest to the socket. To lead it to the power inlet of your model, give the point
in pixels of the block model facing north, as Blockbench shows them (since 1.2.0):

```java
device.input(InputSpec.constantPower(230, () -> watts).plug().cordAt(4, 3, 15));                      // plug sticks out of the back
device.input(InputSpec.constantPower(230, () -> watts).plug().cordAt(16, 3, 8, RelativeSide.RIGHT));  // or out of another side
```

x runs from west to east, y upwards, z from the front (0) to the back (16); -16 to 32 is allowed. The point turns with the
block's `facing`. The client draws the cord, so build the device in the block entity's constructor, not only on the server.

### Clean power

`reading().waveform()` tells how good the power is. `distortion()` is that of an AC wave: 0 for a sine, 0.48 for a square
wave. `ripple()` is the swing left on DC: 0.08 behind a bare rectifier, 0.02 behind a switching converter, 0 from a battery.
Computer power supplies are built to stay below 0.01. What your device does with dirty power is up to you.
A DC source of yours states its own with `OutputSpec.ripple(0.02)`.

### Starting current

`InputSpec.constantPower(230, () -> 750).ac().starting(6, 1)` draws six times its current at first and settles within a
second, as a motor does. It starts again whenever its demand was 0 or the line was dead. A fuse rated for the running
current blows; a breaker holds.

### Temperature

```java
device.input(InputSpec.constantPower(230, () -> watts)).temperature(() -> celsius);   // since 1.4.0
```

The oscilloscope, the thermal camera and the multimeter then show how hot your device is, and `ElectricalGrid.temperature`
gives it to other mods. VoltCraft only displays the number: how the device warms up, and what happens when it gets too
hot, is up to you. A simple model for `electricalTick`, in watts, watts per kelvin and joules per kelvin:

```java
celsius += (watts - cooling * (celsius - airCelsius)) * VoltcraftApi.TICK_SECONDS / heatCapacity;
```

Return `Double.NaN` while the temperature is not known.

### Status

`reading()` holds volts, amps, watts, frequency, waveform and a status. Most devices need only `isPowered()`.

| Status | Meaning | Powered |
| --- | --- | --- |
| `NO_POWER` | no voltage, or an output that is off | no |
| `NOMINAL` | within its rating | yes |
| `BROWNOUT` | too little voltage; electronics draw nothing and try again after a second | no |
| `OVERVOLTAGE` | a little too much | yes |
| `SURGE` | over 1.3 times the maximum; electronics disconnect until `reset()` | no |
| `WRONG_CURRENT` | AC instead of DC, or the other way round | no |
| `REVERSED` | plus and minus swapped | no |
| `OVERLOAD` | an output gives all it can and its voltage sags | yes |
| `TRIPPED` | an output met another frequency or phase and disconnected until `reset()` | no |

After a chunk loads, give the circuit a few ticks before you treat `NO_POWER` as a failure.

## A source

```java
device.output(OutputSpec.dc(() -> burning ? 24 : 0, () -> 40).internalResistance(0.02));
device.output(OutputSpec.ac(() -> 230, () -> 10).wave(50, Waveform.SINE));
```

The grid takes what the wiring asks for, up to the current limit. Your device pays for it: burn fuel by
`output().reading().watts()`. A device may have both an input and an output, such as a power supply; then the input
demand is what the output gave, divided by the efficiency. The input and the output must not share a side.

Both screws of one port may sit on the same side, side by side: `.terminals(RelativeSide.BACK, RelativeSide.BACK)`.
Plus or live is on the left of someone looking at it. Players join such a face with thin wires, which go to the screw
they were led to, or with a mains cable; a whole-block cable there shorts them.

An output that feeds a short circuit for two ticks trips: its status is `TRIPPED` and it stays off until `output().reset()`.

## Time

Stored energy moves 24 times faster than the clock (`VoltcraftApi.TIME_SCALE`; it was 72 before API 1.3.1): an hour of play
is a day of use. Do not copy the number, it may change again.
Count work with `VoltcraftApi.wattHoursPerTick(watts)` and your machine stays in balance with batteries, panels and fuel.
Typical figures of real devices are in the [plan](../wiki/implementation-plan.md).

## Measuring

`ElectricalGrid` reads any circuit as the multimeter does: `wire`, `voltsBetween`, `device`, `stateOfCharge`, `temperature`. A reading
walks the whole circuit, so take it a few times a second at most. The multimeter, the terminal labels and the cables
find your devices without any work on your side.

### Switches and protection

```java
ElectricalGrid.switchState(level, pos)   // Optional<SwitchState>: CLOSED, OPEN or TRIPPED, since 1.6.0
```

It answers for the contactor, knife switch, wall switch, circuit breaker, residual-current breaker and fuse box, and for the
main breaker of a distribution panel. It reads the block only, so it is cheap. `TRIPPED` means that a breaker opened by itself
or that a fuse has blown; a fuse box without a cartridge is `OPEN`. The levers of the panel only know up and down, so a
tripped one is `OPEN` too. You cannot switch or reset anything here: a contactor follows redstone, a breaker waits for a player.

To be told instead of asking (since 1.6.0):

```java
NeoForge.EVENT_BUS.addListener((ProtectionEvent event) -> {
    if (event.kind() == ProtectionEvent.Kind.TRIPPED) {
        alarm(event.level(), event.pos());
    }
});
```

There is one event for each trip and one for each reset, on the server, after the calculation of the grid, so you may change
blocks in it. It covers breakers, fuses and all breakers of a distribution panel. A blown fuse is reset by a new cartridge, not by
pulling out the old one.

### Energy meter

The household meter sits between the supply and the panel and counts what the house uses. It never goes back, keeps its
number when it is taken down, and does not count what the house feeds into the supply.

```java
ElectricalGrid.energyMeter(level, pos).ifPresent(meter -> bill(meter.wattHours()));   // also watts, volts, amps; the metering socket too; since 1.6.0
```

Remember the number at your last reading and charge for the difference. Watt-hours count at `VoltcraftApi.TIME_SCALE`.

## Tools with replaceable cells

```java
public class RadioItem extends Item implements BatteryPowered {
    private static final BatteryBaySpec BAY = new BatteryBaySpec(CellSize.AA, 4, 0.5, 3.6); // cells, watts, lowest volts

    @Override
    public BatteryBaySpec batteryBay() { return BAY; }
}
```

`batteryStatus` says whether it can run, `drainBattery` takes the energy, `openBatteryBay` opens the window for swapping cells.

## Phones and laptops

A phone, its screen, its networks and its charger belong to your mod. VoltCraft supplies the battery inside, with charge,
wear and voltage, so no VoltCraft item is needed:

```java
public class PhoneItem extends Item implements RechargeableItem {
    private static final BuiltInBattery BATTERY = new BuiltInBattery(BuiltInBattery.Chemistry.NICD, 0.8, 5); // about 1990

    public PhoneItem() { super(new Properties().stacksTo(1)); }

    @Override
    public BuiltInBattery builtInBattery() { return BATTERY; }
}
```

The phone calls `drainBattery(stack, watts, ticks)` while it is on. A charging dock is an ordinary device: a
constant-power input that asks for `chargingWatts(stack)` and passes the watts it received to `chargeBattery(stack, watts, 1)`.

## Optional dependency

Keep every use of the API in one class and load that class only when VoltCraft is present:

```java
MainsPower mains = ModList.get().isLoaded("voltcraft") ? new VoltCraftPower(this) : new FreePower();
```

Your block entity cannot implement `ElectricalDeviceHost` then, so register its device as a capability. The meter and the
cables find it there:

```java
bus.addListener((RegisterCapabilitiesEvent event) -> event.registerBlockEntity(VoltcraftApi.DEVICE,
    MyMod.COMPUTER_ENTITY.get(), (computer, nothing) -> deviceOf(computer)));
```

[TactCraft](https://github.com/ostapyrih/TactCraft) powers its computers this way.

## Machines that only know FE

They need no code: two Energy Bridges convert both ways at the same rate, **100 W for 1 FE per tick**. Each loses 5% and
takes 5 W for itself, so going there and back loses about a tenth and can never gain.

| Block | From | To | Without end | Buffer |
|---|---|---|---|---|
| `converter_eu` | 230 V AC, L and N at the back | FE, on the other sides | 32 FE per tick for 3.4 kW | 2500 FE, gives up to 128 per tick |
| `converter_fe` | FE, on every side but front and back | 230 V 50 Hz, L and N at the back, two sockets in front | 3 kW for 31.6 FE per tick | 2500 FE, takes up to 128 per tick |

`converter_fe` switches on at 250 FE and off below 40.

`ElectricalGrid.energyBridge(level, pos)` works for both: which way it goes, the FE of the last tick, the most it converts
without end and the watts lost as heat (since 1.6.0). The 230 V side and the reason for a stop are in `ElectricalGrid.device`,
the stored FE in NeoForge's energy capability.

## Materials

The metals carry the common tags, so recipes of any mod take them, and VoltCraft's recipes take those of other mods (since 0.9):
`c:ingots/lead`, `nickel`, `silver`, `zinc`, `aluminum`, `lithium` and `c:nuggets/silver`.
