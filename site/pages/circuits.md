# Ready circuits

Build them from top to bottom. The circles are screws, the small plates are plugs and mains cable. The words on the right say which side of the block to look for.

## Generator and a plug

One cord, no other wires. Good for the first evening.

```flow
generator_portable_inverter ; out=plug @front ; note=Coal in, then pull the cord
!Any device with a plug ; in=plug ; note=Up to 1800 W together
```

1. Right-click the generator with coal or another fuel.
2. Right-click it with an empty hand until the engine catches: 2 to 5 pulls when cold.
3. Craft a [cord](house.html#cords-and-plugs). Hold it, right-click the device, then a socket on the generator. The cord reaches 3 blocks.

## Sun, battery and 230 V

The panel charges the battery through the controller, and the inverter makes 230 V from the battery.

```flow
solar_panel_monocrystalline ; out=+ - @+ front, − back ; note=Open sky above it
charge_controller_mppt ; in=+ - @back ; out=+ - @front ; note=Set it to 48V Bank
battery_block_lifepo4 ; in=+ - @+ left, − right ; out=+ - @the same screws ; note=48 V
inverter_pure_sine ; in=+ - @back ; out=plug @front ; note=Set it to 48V In
!Any device with a plug ; in=plug
```

1. Panel **+** to the controller's **+** on its back, panel **−** to **−** on its back.
2. Right-click the controller and choose **48V Bank**. It starts at 24 V and will not charge this battery until you do. If it has already tripped, press **RESET TRIP** there.
3. Controller front **+** and **−** to the battery **+** and **−**.
4. The same battery screws take a second pair of wires, to the back of the inverter. Use the [[cable_copper_heavy]] here.

![The multimeter on a charge controller between a panel and a battery](images/solar.png)

> More panels? Join all plus wires together and all minus wires together. That adds the power and keeps the voltage. The controller gives the battery up to 60 A.

## A generator charges a battery

For cloudy days, or before the first solar panel.

```flow
generator_portable_inverter ; out=plug @front ; note=Any 230 V socket will do
battery_charger_mains ; in=plug @back ; out=+ - @front ; note=Nothing to set
battery_block_lifepo4 ; in=+ - @+ left, − right
```

1. Charger front **+** to the battery **+**, front **−** to the battery **−**.
2. Join the charger to a socket with a [[cord_schuko]]: click one, then the other.
3. Right-click the charger: it shows the charge and the current. When the battery is full, it stops by itself.

It takes about 1600 W, nearly all a portable generator can give, so do not run a kettle beside it.

## Several batteries

Join plus with plus and minus with minus, and only batteries of the same kind. The voltage stays, the capacity adds up.

To get a higher voltage, chain them: **+** of the first to **−** of the second. The free **−** and **+** are the new terminals. Four [[battery_block_lead_acid]] in a chain give 48 V.

Batteries in a chain may start with different charge. The one that is full first lets a small current past it, about a tenth of its capacity, and the others catch up slowly. It is quicker to charge each of them full on its own first.

## Charging AA and 18650 cells

```flow
socket_single ; out=plug ; note=with a USB adapter in it
battery_charger ; in=plug @top ; note=5 V by a USB cable, four bays
```

1. Click a live 230 V socket with a [[adapter_usb]]. The sockets of a generator, an inverter or an extension lead will do too.
2. Join the charger to the adapter with a [[cord_usb]]: click one, then the other. It reaches 3 blocks.
3. Right-click the charger and put the cells in. A **red** lamp means charging, a **green** one full.

The cells share the 10 W of the adapter. One cell gets up to 2 A. Four [[battery_18650_li_ion]] get about 0.5 A each, four AA NiMH 1.25 A each, because their voltage is lower. So four only take longer, and when one is full, the rest get its share. One device fits on an adapter. To take it out, click it with an empty hand: first comes the cable, then the adapter.

No mains nearby? A [[socket_usb_dc]] on a 12 or 24 V battery feeds the charger as well.

The [[battery_bench]] charges cells too and plugs straight into 230 V.

## 230 V to machines of other mods (FE)

```flow
generator_portable_inverter ; out=L N @back
converter_eu ; in=L N @back ; out=FE @any but the back ; note=100 W make 1 FE per tick, 32 at most
!An FE machine or cable ; in=FE
```

Lead one [[cable_mains]] or two single wires from L and N to L and N. The bridge loses 5% and gives FE on every side except the back.

## FE from other mods to 230 V

```flow
!An FE generator or cable ; out=FE
converter_fe ; in=FE @any but the back ; out=L N @back ; note=Up to 3 kW, starts at 250 FE
```

It also has two sockets in front, so a device with a plug needs no wires.

## Three phases

```flow
generator_three_phase ; out=L1 L2 L3 N @back ; note=6 kW, 230 V per line, 400 V between lines
rectifier_three_phase ; in=L1 L2 L3 N @back ; out=+ - @front ; note=540 V DC
!A 540 V DC consumer ; in=+ -
```

Machines with a red plug go straight into the red socket on the front of the generator, or into a [[socket_cee_16]] on the wall.
