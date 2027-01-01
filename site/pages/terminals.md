# Where the terminals are

Every picture is a view from above. **You stand at the bottom**, where you stood when you placed the block, so its front looks at you.

> You do not have to remember this. Hold a wire or the multimeter, look at a side of a block and read the name of the screw.

- **+** and **−** are DC, **L** and **N** are AC.
- An **orange** screw without a letter is a contact: it does not matter which way round.
- If you look at the screws from behind the block, **+** or **L** is on the left.

## Batteries and solar panels

Plus and minus are on **opposite** sides.

- **Batteries and the rack:** plus on your **left**, minus on your **right**. The screws sit on top.
- **Solar panels:** plus in **front**, minus at the **back**, under the panel.

@device battery_block_lifepo4 battery_block_lead_acid battery_block_lto battery_block_nimh battery_block_nicd battery_rack_modular solar_panel_monocrystalline solar_panel_polycrystalline solar_panel_thin_film solar_panel_concentrator capacitor_bank

## Solar controller and DC converters

In at the back, out at the front.

@device charge_controller_mppt converter_dc_buck converter_dc_boost converter_dc_buck_boost regulator_linear_ldo

## Battery block charger

The plug is at the back, plus and minus for the battery are at the front.

@device battery_charger_mains

## Inverters

The battery goes to the back. 230 V comes out on the **left** side on screws, and on the front in sockets.

@device inverter_square_wave inverter_modified_sine inverter_pure_sine inverter_hybrid_ess inverter_grid_tie

> The front is for plugs only. For a cable to the house look for the L and N screws on the left.

## Generators

@device generator_portable_inverter generator_three_phase generator_hand_crank

## Rectifiers, transformers and the FE bridges

@device rectifier_bridge rectifier_active_synchronous rectifier_three_phase transformer_ac_step_down transformer_ac_step_up converter_eu converter_fe

## Breakers and fuses

They sit in line: one end at the front, the other at the back.

@device circuit_breaker residual_current_breaker fuse_box

## On the wall

| Block | Where the wires go |
|---|---|
| [[socket_single]], [[socket_double]], [[light_switch]] | any edge; a mains cable needs one click. Single wires: left half L, right half N |
| [[socket_usb]] | the same as a socket |
| [[socket_usb_dc]], [[dc_terminal]] | any edge; a low-voltage cable needs one click. Single wires: left half **+**, right half **−** |
| [[junction_box]] | any edge. Single wires, from the left: L1, L2, L3, N |
| [[socket_cee_16]], [[socket_cee_32]] | any edge. Single wires, from the left: L1, L2, L3, N |
| [[distribution_panel]] | supply on top; group 1 left, group 2 below, group 3 right |
| [[modular_panel_6]], [[modular_panel_12]] | the same as the distribution panel |
| [[socket_outdoor]], [[socket_meter]], [[timer_switch]], [[dimmer]] | the same as a socket |
| [[junction_box_outdoor]] | the same as a junction box |
| [[switch_two_way]] | single wires only. Middle screw: supply or lamp; outer screws: the two wires to the other switch |
| [[switch_crossover]] | single wires only. Two left screws: one side; two right screws: the other side |
| [[energy_meter]] | supply on top; the house left, right or below |

They take wires that lie on the **same wall**. Lead the wire onto that wall first.

## Creative blocks

The Creative Power Generator and the Creative Electrical Load have plus or L on the back and minus or N on the front.
