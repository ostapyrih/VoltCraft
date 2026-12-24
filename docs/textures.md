# Текстури VoltCraft

Разом 203 файли, які гра справді використовує.

Теки: `src/main/resources/assets/voltcraft/textures/block/` і `.../textures/item/`. Щоб замінити текстуру, поклади PNG з тією самою назвою на місце старої, код міняти не треба.

* Зараз усі текстури 16×16. Можна й 32×32 або 64×64, головне квадрат і степінь двійки.
* Блоки малюй без прозорості: прозорі пікселі блока гра покаже непрозорими.
* Вікна блоків малює код, текстур для них немає.
* Логотип мода: `src/main/resources/assets/voltcraft/icon.png`, 128×128.

## Перетворювачі (90 файлів, різних зараз 26)

`front` це вихід +, `right` вихід −, `back` вхід +, `left` вхід −. `right` і `left` названо з погляду самого блока: якщо дивитися на `front`, то `right` буде ліворуч від тебе. Зараз майже всі ці блоки однакові: у всіх 15 спільний низ, у 7 DC-блоків спільний перед, у 5 інверторів і 2 трансформаторів теж. Щоб їх розрізняти, найважливіше намалювати різні `front` і `top`.

Кожен блок має файли: `<назва>_front.png`, `<назва>_back.png`, `<назва>_left.png`, `<назва>_right.png`, `<назва>_top.png`, `<назва>_bottom.png`.

| Назва файлу | Що це |
|---|---|
| `charge_controller_mppt` | MPPT Solar Charge Controller (60A) |
| `converter_dc_buck` | Buck Step-Down Converter |
| `converter_dc_boost` | Boost Step-Up Converter |
| `converter_dc_buck_boost` | Buck-Boost SEPIC Converter |
| `regulator_linear_ldo` | Linear LDO Voltage Regulator |
| `converter_eu` | Rotary Energy Bridge (230V AC to FE) |
| `rectifier_bridge` | Full-Wave Bridge Rectifier |
| `rectifier_active_synchronous` | Active Synchronous Rectifier |
| `inverter_square_wave` | Square Wave Inverter (1500W) |
| `inverter_modified_sine` | Modified Sine Wave Inverter (3000W) |
| `inverter_pure_sine` | Pure Sine Wave SPWM Inverter (5000W) |
| `inverter_grid_tie` | Synchronous Grid-Tie Inverter (6000W) |
| `inverter_hybrid_ess` | Hybrid Multi-Mode Inverter ESS (8000W) |
| `transformer_ac_step_down` | AC Step-Down Transformer (230V to 24V) |
| `transformer_ac_step_up` | AC Step-Up Transformer (24V to 230V) |

## Генератори (10 файлів, різних зараз 10)

`front` це −, `back` це +. `side` іде на обидва боки. У паливного вихлоп іде збоку.

Кожен блок має файли: `<назва>_front.png`, `<назва>_back.png`, `<назва>_side.png`, `<назва>_top.png`, `<назва>_bottom.png`.

| Назва файлу | Що це |
|---|---|
| `generator_hand_crank` | Hand-Crank DC Dynamo (100W) |
| `generator_portable_inverter` | Portable Inverter Generator (1.8kW 230V AC) |

## Сонячні панелі (12 файлів, різних зараз 12)

Блок має висоту пів блока, тому від `side` видно лише нижні 8 пікселів.

Кожен блок має файли: `<назва>_top.png`, `<назва>_side.png`, `<назва>_bottom.png`.

| Назва файлу | Що це |
|---|---|
| `solar_panel_monocrystalline` | Monocrystalline PERC Solar Panel (215W) |
| `solar_panel_polycrystalline` | Polycrystalline Solar Panel (170W) |
| `solar_panel_thin_film` | Thin-Film CdTe Solar Panel (150W) |
| `solar_panel_concentrator` | Concentrated Photovoltaic Panel (320W CPV) |

## Батареї, стійка й творчі блоки (24 файлів, різних зараз 19)

`side` іде на всі чотири боки, тому плюс і мінус показує лише `top`: верхній край картинки це перед (−), нижній це зад (+). Збережи ці позначки, коли малюватимеш.

Кожен блок має файли: `<назва>_side.png`, `<назва>_top.png`, `<назва>_bottom.png`.

| Назва файлу | Що це |
|---|---|
| `battery_block_lead_acid` | Heavy Lead-Acid Battery Bank (12V 120Ah) |
| `battery_block_lifepo4` | LiFePO4 Battery Block (48V 100Ah) |
| `battery_block_lto` | Lithium-Titanate (LTO) Block (24V 60Ah) |
| `battery_block_nicd` | NiCd Battery Pack Block (24V 30Ah) |
| `battery_block_nimh` | NiMH Battery Pack Block (24V 50Ah) |
| `battery_rack_modular` | Modular 18650 Battery Rack |
| `creative_generator` | Creative Power Generator |
| `creative_load` | Creative Electrical Load |

## Ізольовані кабелі (10 файлів, різних зараз 10)

Файл без суфікса це ізоляція, `_end` це голий торець. Кабель має вигляд повного куба.

Кожен блок має файли: `<назва>.png`, `<назва>_end.png`.

| Назва файлу | Що це |
|---|---|
| `cable_copper_insulated` | Insulated Copper Cable |
| `cable_copper_heavy` | Heavy Industrial Copper Cable |
| `cable_silver_precision` | Silver Precision Wire |
| `cable_gold_bus` | Gold Bus Cable |
| `conduit_superconductor` | Cryogenic Superconductor Conduit |

## Голі кабелі (4 файлів, різних зараз 4)

Одна текстура на всі шість боків куба.

| Назва файлу | Що це |
|---|---|
| `cable_copper_bare.png` | Bare Copper Wire |
| `cable_aluminum_transmission.png` | Aluminum Transmission Line |
| `cable_steel_fence.png` | Galvanized Steel Fence Wire |
| `cable_nichrome_heating.png` | Nichrome Heating Wire |

## Комутація (6 файлів, різних зараз 6)

Одна текстура на всі шість боків. Увімкнений і вимкнений стан мають однаковий вигляд.

| Назва файлу | Що це |
|---|---|
| `copper_busbar.png` | Copper Busbar |
| `junction_box.png` | Junction Box |
| `knife_switch.png` | Manual Knife Switch |
| `contactor_relay.png` | Electromagnetic Contactor Relay |
| `circuit_breaker.png` | Resettable Circuit Breaker |
| `fuse_box.png` | Cartridge Fuse Box |

## Руди (12 файлів, різних зараз 12)

Одна текстура на всі боки. `deepslate_` це та сама руда в глибинному сланці.

| Назва файлу | Що це |
|---|---|
| `deepslate_ore_bauxite.png` | Deepslate Bauxite Ore |
| `deepslate_ore_galena.png` | Deepslate Galena Ore |
| `deepslate_ore_pentlandite.png` | Deepslate Pentlandite Ore |
| `deepslate_ore_quartz.png` | Deepslate Quartz Ore |
| `deepslate_ore_sphalerite.png` | Deepslate Sphalerite Ore |
| `deepslate_ore_spodumene.png` | Deepslate Spodumene Ore |
| `ore_bauxite.png` | Bauxite Ore |
| `ore_galena.png` | Galena Ore |
| `ore_high_purity_quartz.png` | High-Purity Quartz Ore |
| `ore_pentlandite.png` | Pentlandite Ore |
| `ore_sphalerite.png` | Sphalerite Ore |
| `ore_spodumene.png` | Spodumene Ore |

## Батарейки (8 файлів, різних зараз 8)

Предмети, фон прозорий.

| Назва файлу | Що це |
|---|---|
| `battery_18650_li_ion.png` | 18650 Li-Ion Cell (3.7V 3000mAh) |
| `battery_21700_high_drain.png` | 21700 High-Drain Li-Ion Cell (3.7V 5000mAh) |
| `battery_cell_alkaline.png` | Alkaline Cell (1.5V 2000mAh) |
| `battery_cell_lisocl2.png` | Industrial Li-SOCl2 Backup Cell (3.6V 1500mAh) |
| `battery_cell_nicd.png` | NiCd Rechargeable Cell (1.2V 1200mAh) |
| `battery_cell_nimh.png` | NiMH Rechargeable Cell (1.2V 2500mAh) |
| `battery_cell_zinc_carbon.png` | Zinc-Carbon Cell (1.5V 800mAh) |
| `battery_coin_cr2032.png` | CR2032 Lithium Coin Cell (3.0V 220mAh) |

## Злитки й сира руда (14 файлів, різних зараз 13)

Предмети, фон прозорий. Зараз `silver_nugget` має ту саму картинку, що й `silver_ingot`.

| Назва файлу | Що це |
|---|---|
| `aluminum_ingot.png` | Aluminum Ingot |
| `fuse_alloy_ingot.png` | Eutectic Fuse Alloy Ingot |
| `lead_ingot.png` | Lead Ingot |
| `lithium_ingot.png` | Lithium Ingot |
| `nichrome_ingot.png` | Nichrome Ingot |
| `nickel_ingot.png` | Nickel Ingot |
| `raw_bauxite.png` | Raw Bauxite |
| `raw_galena.png` | Raw Galena |
| `raw_pentlandite.png` | Raw Pentlandite |
| `raw_sphalerite.png` | Raw Sphalerite |
| `raw_spodumene.png` | Raw Spodumene |
| `silver_ingot.png` | Silver Ingot |
| `silver_nugget.png` | Silver Nugget |
| `zinc_ingot.png` | Zinc Ingot |

## Деталі (13 файлів, різних зараз 13)

Предмети, фон прозорий.

| Назва файлу | Що це |
|---|---|
| `bms_logic_board.png` | Battery Management System (BMS) Board |
| `copper_magnet_wire.png` | Enameled Copper Magnet Wire |
| `doped_wafer_n.png` | N-Doped Silicon Wafer |
| `doped_wafer_p.png` | P-Doped Silicon Wafer |
| `filter_capacitor_electrolytic.png` | Electrolytic Filter Capacitor |
| `mosfet_power_transistor.png` | Power MOSFET Transistor |
| `photovoltaic_cell.png` | Photovoltaic Solar Cell |
| `pure_silica_dust.png` | High-Purity Silica Dust |
| `rubber_sheet.png` | Vulcanized Rubber Dielectric Sheet |
| `schottky_diode.png` | Schottky Barrier Diode |
| `silicon_boule.png` | Monocrystalline Silicon Boule |
| `silicon_wafer.png` | Polished Silicon Wafer |
| `transformer_core_laminated.png` | Laminated Transformer Core |

## Не малювати (25 файлів)

Ці файли гра не використовує:

`block/battery_block_lead_acid.png`, `block/battery_block_lifepo4.png`, `block/battery_block_lto.png`, `block/battery_block_nicd.png`, `block/battery_block_nimh.png`, `block/battery_rack_modular.png`, `block/charge_controller_mppt_side.png`, `block/converter_dc_boost_side.png`, `block/converter_dc_buck_boost_side.png`, `block/converter_dc_buck_side.png`, `block/converter_eu_side.png`, `block/creative_generator.png`, `block/creative_load.png`, `block/deepslate_ore_high_purity_quartz.png`, `block/inverter_grid_tie_side.png`, `block/inverter_hybrid_ess_side.png`, `block/inverter_modified_sine_side.png`, `block/inverter_pure_sine_side.png`, `block/inverter_square_wave_side.png`, `block/ore_quartz.png`, `block/rectifier_active_synchronous_side.png`, `block/rectifier_bridge_side.png`, `block/regulator_linear_ldo_side.png`, `block/transformer_ac_step_down_side.png`, `block/transformer_ac_step_up_side.png`.
