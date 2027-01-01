# Batteries

## Battery blocks

![From the left: the bench, a cell rack, NiMH, NiCd, LTO, LiFePO₄ and lead-acid](images/batteries.png)

| Battery | Volts | Energy | Set controller and inverter to |
|---|---|---|---|
| [[battery_block_lifepo4]] | 48 V | 4.8 kWh | 48 V |
| [[battery_block_lead_acid]] | 12 V | 1.44 kWh | 12 V |
| [[battery_block_lto]] | 24 V | 1.44 kWh | 24 V |
| [[battery_block_nimh]] | 24 V | 1.2 kWh | 24 V |
| [[battery_block_nicd]] | 24 V | 0.72 kWh | 24 V |

- New lithium, NiMH and NiCd packs come **30% charged**, lead-acid comes full.
- Right-click a battery with an empty hand to see its charge, health and temperature.
- [[battery_block_lifepo4]] and [[battery_block_lto]] have five lamps in front, one for each fifth of the charge. A single red one: almost empty, or the protection has cut the battery off.
- A mined battery keeps its charge.
- In the cold a battery takes no charge: [[battery_block_lifepo4]] and [[battery_block_nimh]] below 0 °C, lead-acid below −15 °C, NiCd below −20 °C. In snowy biomes use [[battery_block_lto]], which holds out to −30 °C.

## How long does it last?

Energy runs 24 times faster than the clock, so you do not wait for days. A full battery feeds a 170 W load through an inverter for about:

| Battery | Time |
|---|---|
| [[battery_block_lifepo4]] | 67 minutes |
| [[battery_block_lead_acid]] | 20 minutes |

One monocrystalline panel fills an empty LiFePO₄ block in about 11 Minecraft days. More panels are faster in proportion.

## Charging a battery block

**From a socket or a generator:** the [[battery_charger_mains]]. Plug it into 230 V and wire **+** and **−** on its front to the battery. It finds the kind of battery by itself, gives up to 1500 W and stops when the battery is full. An empty LiFePO₄ block takes about 10 minutes. [See the circuit](circuits.html#a-generator-charges-a-battery).

- It charges up to 60 V: one LiFePO₄ block, up to two LTO, NiMH or NiCd blocks in a chain, or up to four lead-acid ones.
- Right-click it to see the charge, volts and amps, or what is wrong.

**From a generator, through the inverter:** the [[inverter_hybrid_ess]] charges its battery with whatever the generator has left over: [how](converters.html#the-hybrid-charges-by-itself).

**From the sun:** panels with the [[charge_controller_mppt]].

> A DC converter is no charger. It holds 12, 24 or 48 V and stops there, while a full battery needs more.

Never connect a battery to AC.

## Several batteries together

- **Side by side** (plus to plus, minus to minus): the volts stay, the hours add up. Use one kind only. The battery nearest to the charger gets more amps at first, because its wire is shorter, and an emptier one is topped up by the others. They even out by themselves and all end up full. To load them evenly from the start, connect the charger's **+** to the first battery and its **−** to the last.
- **In a chain** (plus to minus): the volts add up. Charge each one full before you join them: a full one lets only a little current past to the rest.

@recipe battery_charger_mains battery_block_lifepo4 battery_block_lead_acid battery_block_lto battery_block_nimh

## Small cells

| Cell | Used in | Rechargeable |
|---|---|---|
| [[battery_cell_nimh]], [[battery_cell_nicd]] | multimeter | yes |
| [[battery_cell_alkaline]], [[battery_cell_zinc_carbon]] | multimeter | no |
| [[battery_cell_nimh_aaa]] | clamp meter | yes |
| [[battery_cell_alkaline_aaa]] | clamp meter | no |
| [[battery_18650_li_ion]] | oscilloscope, thermal camera, rack | yes |
| [[battery_21700_high_drain]] | rack | yes |
| [[battery_coin_cr2032]], [[battery_cell_lisocl2]] | nothing in VoltCraft itself, they are for devices of other mods | no |

Charge them in the [[battery_charger]], a small tray that runs on 5 V from a [[adapter_usb]]: [how to join it](circuits.html#charging-aa-and-18650-cells). Or use the [[battery_bench]], which plugs into a 230 V socket and charges cells even inside a tool.

Cells lose charge in a chest too. NiMH is the worst: about a third in 30 Minecraft days.

@recipe battery_cell_nimh battery_18650_li_ion battery_charger adapter_usb cord_usb battery_bench

## The rack

The [[battery_rack_modular]] makes one battery from up to 16 cells of one kind.

- Right-click with a cell to put it in, Shift + right-click with an empty hand to take one out.
- Right-click with a [[copper_busbar]] to change between **series**, where the volts add up, and **parallel**, where the voltage of one cell stays.
- Thirteen lithium cells in series make about 48 V.
- You see the cells in their places, and the strips that join them: in series every second cell stands on its head, in parallel all stand alike.

## Power stations

A battery, an inverter, a solar controller and a charger in one case. Put it down and plug devices in: not a single wire to lay.

![The large, medium and small station, the small one on a folding panel](images/stations.png)

| Station | Energy | Sockets together | Small things of a house, 47 W | Fills from a socket in |
|---|---|---|---|---|
| [[power_station_256]] | 256 Wh | 300 W | about 10 minutes | 2 minutes |
| [[power_station_1024]] | 1024 Wh | 1800 W | about 40 minutes | 2 minutes |
| [[power_station_3600]] | 3600 Wh | 3600 W | about 2.5 hours | 3 minutes |

- **In front:** 230 V sockets, USB, USB-C and a round 12 V port for 3 A. The screen shows the charge, and below it the watts in and out.
- **Behind:** a 230 V inlet for a [[cord_schuko]] and the solar input for a [[cord_solar]].
- **Backup:** put it between a socket and a computer. When the mains fail the computer stays on.
- **Too much load** switches the sockets off. Unplug something and click the station with an empty hand. The medium one does not run a 2000 W kettle, the large one does.
- Mine it and it keeps its charge. The large one is heavy and slows you down.
- It has no screws, so it cannot feed the wires of a house. For that take a battery block with an inverter.

**From the sun:** a [folding panel](power.html#folding-panels) with its lead, or ordinary panels: wire them to a [[dc_terminal]] and plug the [[cord_solar]] in there. The small station takes 11 to 30 V, the medium one up to 60 V, the large one up to 150 V. A car battery on the same terminal charges it too.

@recipe power_station_256 power_station_1024 power_station_3600 cord_solar

## Power banks

[[power_bank_37]] and [[power_bank_74]] charge what you carry. Click in the air to switch one on: it charges the devices in your inventory. Click the ground to put it down and use its USB and USB-C ports.

They charge from an [[adapter_usb_c]], an [[adapter_usb]] or a folding panel.

@recipe power_bank_37 power_bank_74
