# Де які клеми

На кожному малюнку вигляд згори. **Ти стоїш унизу**, там, де стояв, коли ставив блок, тому його перед дивиться на тебе.

> Запамʼятовувати це не треба. Візьми дріт або мультиметр, подивися на бік блока і прочитай назву гвинта.

- **+** і **−** це постійний струм, **L** і **N** змінний.
- **Помаранчевий** гвинт без літери це контакт: йому байдуже, з якого боку струм.
- Якщо дивитися на гвинти ззаду блока, **+** або **L** буде ліворуч.

## Батареї й сонячні панелі

Плюс і мінус на **протилежних** боках.

- **Батареї та стійка:** плюс **ліворуч** від тебе, мінус **праворуч**. Гвинти зверху.
- **Сонячні панелі:** плюс **спереду**, мінус **ззаду**, під самою панеллю.

@device battery_block_lifepo4 battery_block_lead_acid battery_block_lto battery_block_nimh battery_block_nicd battery_rack_modular solar_panel_monocrystalline solar_panel_polycrystalline solar_panel_thin_film solar_panel_concentrator capacitor_bank

## Сонячний контролер і перетворювачі

Вхід ззаду, вихід спереду.

@device charge_controller_mppt converter_dc_buck converter_dc_boost converter_dc_buck_boost regulator_linear_ldo

## Зарядний пристрій для батарей

Вилка ззаду, а плюс і мінус для батареї спереду.

@device battery_charger_mains

## Інвертори

Батарею підключай ззаду. 230 В виходять **зліва** на гвинти і спереду в розетки.

@device inverter_square_wave inverter_modified_sine inverter_pure_sine inverter_hybrid_ess inverter_grid_tie

> Перед лише для вилок. Кабель до хати чіпляй до гвинтів L і N зліва.

## Генератори

@device generator_portable_inverter generator_three_phase generator_hand_crank

## Випрямлячі, трансформатори й мости FE

@device rectifier_bridge rectifier_active_synchronous rectifier_three_phase transformer_ac_step_down transformer_ac_step_up converter_eu converter_fe

## Автомати й запобіжники

Їх ставлять у розрив: один кінець спереду, другий ззаду.

@device circuit_breaker residual_current_breaker fuse_box

## На стіні

| Блок | Куди вести дроти |
|---|---|
| [[socket_single]], [[socket_double]], [[light_switch]] | будь-який край; мережевому кабелю досить одного кліка. Окремі дроти: ліва половина L, права N |
| [[socket_usb]] | так само, як у звичайної розетки |
| [[socket_usb_dc]], [[dc_terminal]] | будь-який край; тонкому кабелю досить одного кліка. Окремі дроти: ліва половина **+**, права **−** |
| [[junction_box]] | будь-який край. Окремі дроти зліва направо: L1, L2, L3, N |
| [[socket_cee_16]], [[socket_cee_32]] | будь-який край. Окремі дроти зліва направо: L1, L2, L3, N |
| [[distribution_panel]] | живлення зверху; група 1 зліва, група 2 знизу, група 3 справа |
| [[modular_panel_6]], [[modular_panel_12]] | так само, як у звичайного щитка |
| [[socket_outdoor]], [[socket_meter]], [[timer_switch]], [[dimmer]] | так само, як у розетки |
| [[junction_box_outdoor]] | так само, як у розподільної коробки |
| [[switch_two_way]] | лише одиночні дроти. Середній гвинт: живлення або лампа; крайні гвинти: два дроти до іншого вимикача |
| [[switch_crossover]] | лише одиночні дроти. Два ліві гвинти: один бік; два праві: другий бік |
| [[energy_meter]] | живлення зверху; хата зліва, справа або знизу |

Вони беруть дроти, які лежать на **тій самій стіні**. Спершу виведи дріт на цю стіну.

## Творчі блоки

У творчого генератора (Creative Power Generator) і творчого навантаження (Creative Electrical Load) плюс або L ззаду, а мінус або N спереду.
