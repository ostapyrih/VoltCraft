# Текстури VoltCraft: завдання для Астри

Мод про електрику для Minecraft 1.21.1.

**✅ Ревізія 104/104 файлів завершена:**
* **96 граней:** оновлено клеми та прибрано старі дублікати на кришках; інший малюнок збережено.
* **8 нових файлів** із розділу 3.3: батарейки AAA й зарядка готові.

**✅ Нова ревізія проводки:**
* ✅ 18 файлів у розділі 3.4: трифазні пристрої й блок конденсаторів.
* ✅ 18 файлів у розділі 3.5: проводка в хаті.

Усе з позначкою ✅ готове, його не чіпати. Коли файл готовий, постав ✅ біля нього.

Усі шляхи нижче рахуються від теки `src/main/resources/assets/voltcraft/textures/`.

## 1. Правила

**Формат**
* PNG, RGBA, 16×16 пікселів. Один файл на одну грань або один предмет.
* Назви й теки не міняти: гра шукає файли саме за ними.
* Чіткі пікселі: без згладжування, розмиття, напівпрозорості та шуму від стиснення.
* Якщо генератор дає велике зображення, зменшити його до 16×16 методом найближчого пікселя й підчистити вручну.
* Блоки повністю непрозорі. У предметів фон прозорий (alpha 0), сам предмет непрозорий, поля приблизно 1 піксель.
* Без тексту й логотипів. Дозволені лише знаки `+` і `−` біля клем.

**Стиль**
* Як у звичайному Minecraft: 3–5 відтінків на матеріал, світло зверху зліва, без чорного контуру навколо блока.
* Реалістичне промислове обладнання: метал, радіатори, гвинти, клеми, мідь, ізоляція.
* Корпуси однієї групи в одному стилі, але кожен блок має впізнаватися з першого погляду за передом і верхом.

**Клеми: маленькі гвинтові затискачі**

Старі клеми були наліпками 6×6 із рамкою й літерою та закривали малюнок. Нова клема це справжній гвинт у кольоровому ізоляторі. Зразок форми та кольорів (зверху було, знизу нові гвинти). **За рішенням Остапа клеми з боків не дублюються зверху**; верхні клеми залишаються тільки там, де підключення справді зверху.

![Клеми: було і треба](terminals.png)

* **Розмір:** 4×4 пікселі разом з ізолятором. Посередині латунний гвинт 2×2, світлий піксель угорі зліва, темний унизу справа. Навколо кільце ізолятора завширшки 1 піксель, чотири кутові пікселі лишаються кольору корпусу.
* **Без рамок, без плашок під клемою, без літер `L`, `N`, `H`.** Полярність показує колір ізолятора:

| Клема | Колір ізолятора |
|---|---|
| `+` постійного струму | червоний `#C8322B` |
| `−` постійного струму | чорний `#1B1B1F`; на темному корпусі верхній і лівий край світліші, щоб клему було видно |
| `L` змінного струму (фаза) | коричневий `#8A4A1F` |
| `N` змінного струму (нуль) | синій `#2F62C9` |
| порт FE | темний ізолятор, замість гвинта червоне сяйво редстоуну 2×2 |

* **Знак `+` або `−`:** лише біля клем постійного струму, праворуч від клеми, 3×3 пікселі, трохи світліший за корпус, ніби витиснений на ньому. На кришках перетворювачів і генераторів немає дубльованих клем або рисок; залишено лише малюнок кришки.
* **Вхід і вихід:** лише на перетворювачах. Риска 4×1 між клемою і краєм грані: вхід блакитний `#6FC6E8`, вихід зелений `#57C25A`. На решті блоків рисок немає.

**Де стоїть клема** (стовпці й рядки від 0, лівий верхній піксель клеми)

| Грань | Клеми 4×4 | Риска 4×1 у рядку 14 |
|---|---|---|
| одна клема (`_front`, `_back`, `_minus`, `_plus`) | стовпець 6, рядок 10 | під клемою |
| пара | стовпці 3 і 9, рядок 10 | під кожною |
| чотири клеми | стовпці 0, 4, 8, 12, рядок 10 | під кожною |
| `_top`, верхній край (лише фізична верхня клема) | стовпець 6, рядок 1 | немає |
| `_top`, нижній край (лише фізична верхня клема) | стовпець 6, рядок 11 | немає |

У парі зліва завжди `+` або `L`, справа `−` або `N`. Чотири клеми зліва направо: `L1` коричнева, `L2` чорна, `L3` сіра, `N` синя. Гра заводить дріт точно на ці місця, тому зсувати їх не можна.

**Розетки на приладах.** Біла розетка 4×4 із двома темними отворами, рядки 4–7. Одна: стовпець 6. Дві: стовпці 3 і 9. Три: стовпці 1, 6 і 11. Шнур виходить із середини розетки.

**⬜** — клеми чи розетки переїхали, файл треба перемалювати. Зараз там тимчасова картинка з правильним розташуванням:

![Клеми й розетки](images/terminals.png)

Місце, яке звільнилося від старої наліпки, заповнити корпусом або малюнком грані. Решту картинки не міняти.

**Як повернуті грані**
* `_front`, `_back`, `_left`, `_right`, `_side`: верх картинки це верх блока.
* `_top`: верхній край картинки це перед блока, нижній це зад, лівий це `_left`, правий це `_right`. На `_top` показувати тільки фізичні верхні клеми (батареї, сонячні панелі); бічні не дублювати.
* `_bottom`: проста основа без клем.

**Не чіпати**: файли `.json`, код Java і теку `src/main/generated`.

**✅** — текстуру оновлено, перевірено у форматі 16×16 RGBA та закомічено. Перевірка в грі окремо.

## 2. Перегенерувати

### Ізольовані кабелі

Блок має вигляд повного куба. Файл без суфікса це ізоляція з чотирьох боків, вона має без шва повторюватися в усі сторони. `_end` це голий торець: коло металу в кільці ізоляції.

| Файл | Що намалювати |
|---|---|
| ✅ `block/cable_copper_insulated.png` | червона гумова ізоляція |
| ✅ `block/cable_copper_insulated_end.png` | тонка мідна жила в товстій червоній ізоляції |
| ✅ `block/cable_copper_heavy.png` | чорна промислова ізоляція з мідною смужкою |
| ✅ `block/cable_copper_heavy_end.png` | товста багатожильна мідь, майже на всю грань |
| ✅ `block/cable_silver_precision.png` | біла гладка ізоляція |
| ✅ `block/cable_silver_precision_end.png` | срібна жила в білій ізоляції |
| ✅ `block/cable_gold_bus.png` | жовта ізоляція |
| ✅ `block/cable_gold_bus_end.png` | золота жила в жовтій ізоляції |
| ✅ `block/conduit_superconductor.png` | холодна блакитна труба з інеєм |
| ✅ `block/conduit_superconductor_end.png` | блакитне сяйво надпровідника всередині труби |

### Голі кабелі

Одна текстура на всі шість граней, без шва в усі сторони.

| Файл | Що намалювати |
|---|---|
| ✅ `block/cable_copper_bare.png` | скручена гола мідь |
| ✅ `block/cable_aluminum_transmission.png` | світлий скручений алюміній |
| ✅ `block/cable_steel_fence.png` | оцинкована сталь, сірий метал |
| ✅ `block/cable_nichrome_heating.png` | ніхромова спіраль, темний метал із ледь помітним червоним жаром |

### Перетворювачі

Найважливіша група: зараз ці 15 блоків майже однакові. `_front` це вихід, `_back` це вхід. Кожному потрібні **різні** `_front` і `_top`. Боки й низ можуть бути в спільному стилі, але колір корпусу свій.

| Файл | Що намалювати |
|---|---|
| ✅ `block/charge_controller_mppt_front.png` | сонячний контролер заряду: екран із сонцем і батареєю; внизу вихід, пара `+` `−` |
| ✅ `block/charge_controller_mppt_back.png` | задня стінка; внизу вхід, пара `+` `−` |
| ✅ `block/charge_controller_mppt_left.png` | бік із решіткою, **без клем** |
| ✅ `block/charge_controller_mppt_right.png` | бік із решіткою, **без клем** |
| ✅ `block/charge_controller_mppt_top.png` | кришка з тим самим знаком, що й на переді, без дубльованих клем |
| ✅ `block/charge_controller_mppt_bottom.png` | основа |
| ✅ `block/converter_dc_buck_front.png` | понижувач напруги: стрілка вниз, котушка; внизу вихід, пара `+` `−` |
| ✅ `block/converter_dc_buck_back.png` | задня стінка; внизу вхід, пара `+` `−` |
| ✅ `block/converter_dc_buck_left.png` | бік із решіткою, **без клем** |
| ✅ `block/converter_dc_buck_right.png` | бік із решіткою, **без клем** |
| ✅ `block/converter_dc_buck_top.png` | кришка з тим самим знаком, що й на переді, без дубльованих клем |
| ✅ `block/converter_dc_buck_bottom.png` | основа |
| ✅ `block/converter_dc_boost_front.png` | підвищувач напруги: стрілка вгору, котушка; внизу вихід, пара `+` `−` |
| ✅ `block/converter_dc_boost_back.png` | задня стінка; внизу вхід, пара `+` `−` |
| ✅ `block/converter_dc_boost_left.png` | бік із решіткою, **без клем** |
| ✅ `block/converter_dc_boost_right.png` | бік із решіткою, **без клем** |
| ✅ `block/converter_dc_boost_top.png` | кришка з тим самим знаком, що й на переді, без дубльованих клем |
| ✅ `block/converter_dc_boost_bottom.png` | основа |
| ✅ `block/converter_dc_buck_boost_front.png` | понижувач і підвищувач: стрілка в обидва боки, дві котушки; внизу вихід, пара `+` `−` |
| ✅ `block/converter_dc_buck_boost_back.png` | задня стінка; внизу вхід, пара `+` `−` |
| ✅ `block/converter_dc_buck_boost_left.png` | бік із решіткою, **без клем** |
| ✅ `block/converter_dc_buck_boost_right.png` | бік із решіткою, **без клем** |
| ✅ `block/converter_dc_buck_boost_top.png` | кришка з тим самим знаком, що й на переді, без дубльованих клем |
| ✅ `block/converter_dc_buck_boost_bottom.png` | основа |
| ✅ `block/regulator_linear_ldo_front.png` | лінійний стабілізатор: великий алюмінієвий радіатор, один транзистор; внизу вихід, пара `+` `−` |
| ✅ `block/regulator_linear_ldo_back.png` | задня стінка; внизу вхід, пара `+` `−` |
| ✅ `block/regulator_linear_ldo_left.png` | бік із решіткою, **без клем** |
| ✅ `block/regulator_linear_ldo_right.png` | бік із решіткою, **без клем** |
| ✅ `block/regulator_linear_ldo_top.png` | кришка з тим самим знаком, що й на переді, без дубльованих клем |
| ✅ `block/regulator_linear_ldo_bottom.png` | основа |
| ✅ `block/converter_eu_front.png` | міст енергії в FE: обертовий двигун, червоне сяйво на виході; внизу вихід, порт FE |
| ✅ `block/converter_eu_back.png` | задня стінка; внизу вхід, пара `L` `N` |
| ✅ `block/converter_eu_left.png` | бік із решіткою, **без клем** |
| ✅ `block/converter_eu_right.png` | бік із решіткою; внизу вихід, порт FE |
| ✅ `block/converter_eu_top.png` | кришка з тим самим знаком, що й на переді, без дубльованих клем |
| ✅ `block/converter_eu_bottom.png` | основа |
| ✅ `block/rectifier_bridge_front.png` | мостовий випрямляч: ромб із чотирьох діодів; внизу вихід, пара `+` `−` |
| ✅ `block/rectifier_bridge_back.png` | задня стінка; внизу вхід, пара `L` `N` |
| ✅ `block/rectifier_bridge_left.png` | бік із решіткою, **без клем** |
| ✅ `block/rectifier_bridge_right.png` | бік із решіткою, **без клем** |
| ✅ `block/rectifier_bridge_top.png` | кришка з тим самим знаком, що й на переді, без дубльованих клем |
| ✅ `block/rectifier_bridge_bottom.png` | основа |
| ✅ `block/rectifier_active_synchronous_front.png` | активний випрямляч: ромб із чотирьох транзисторів, зелена плата; внизу вихід, пара `+` `−` |
| ✅ `block/rectifier_active_synchronous_back.png` | задня стінка; внизу вхід, пара `L` `N` |
| ✅ `block/rectifier_active_synchronous_left.png` | бік із решіткою, **без клем** |
| ✅ `block/rectifier_active_synchronous_right.png` | бік із решіткою, **без клем** |
| ✅ `block/rectifier_active_synchronous_top.png` | кришка з тим самим знаком, що й на переді, без дубльованих клем |
| ✅ `block/rectifier_active_synchronous_bottom.png` | основа |
| ✅ `block/inverter_square_wave_front.png` | дешевий інвертор: екран із прямокутною хвилею; **одна розетка**, без клем |
| ✅ `block/inverter_square_wave_back.png` | задня стінка; внизу вхід, пара `+` `−` |
| ✅ `block/inverter_square_wave_left.png` | бік із решіткою, **без клем** |
| ✅ `block/inverter_square_wave_right.png` | бік із решіткою; внизу вихід, пара `L` `N` |
| ✅ `block/inverter_square_wave_top.png` | кришка з тим самим знаком, що й на переді, без дубльованих клем |
| ✅ `block/inverter_square_wave_bottom.png` | основа |
| ✅ `block/inverter_modified_sine_front.png` | інвертор: екран зі східчастою хвилею; **дві розетки**, без клем |
| ✅ `block/inverter_modified_sine_back.png` | задня стінка; внизу вхід, пара `+` `−` |
| ✅ `block/inverter_modified_sine_left.png` | бік із решіткою, **без клем** |
| ✅ `block/inverter_modified_sine_right.png` | бік із решіткою; внизу вихід, пара `L` `N` |
| ✅ `block/inverter_modified_sine_top.png` | кришка з тим самим знаком, що й на переді, без дубльованих клем |
| ✅ `block/inverter_modified_sine_bottom.png` | основа |
| ✅ `block/inverter_pure_sine_front.png` | якісний інвертор: екран із плавною синусоїдою; **дві розетки**, без клем |
| ✅ `block/inverter_pure_sine_back.png` | задня стінка; внизу вхід, пара `+` `−` |
| ✅ `block/inverter_pure_sine_left.png` | бік із решіткою, **без клем** |
| ✅ `block/inverter_pure_sine_right.png` | бік із решіткою; внизу вихід, пара `L` `N` |
| ✅ `block/inverter_pure_sine_top.png` | кришка з тим самим знаком, що й на переді, без дубльованих клем |
| ✅ `block/inverter_pure_sine_bottom.png` | основа |
| ✅ `block/inverter_grid_tie_front.png` | мережевий інвертор: синусоїда й значок опори лінії; **без розеток**, без клем |
| ✅ `block/inverter_grid_tie_back.png` | задня стінка; внизу вхід, пара `+` `−` |
| ✅ `block/inverter_grid_tie_left.png` | бік із решіткою, **без клем** |
| ✅ `block/inverter_grid_tie_right.png` | бік із решіткою; внизу вихід, пара `L` `N` |
| ✅ `block/inverter_grid_tie_top.png` | кришка з тим самим знаком, що й на переді, без дубльованих клем |
| ✅ `block/inverter_grid_tie_bottom.png` | основа |
| ✅ `block/inverter_hybrid_ess_front.png` | гібридний інвертор: синусоїда, батарея й сонце; **три розетки**, без клем |
| ✅ `block/inverter_hybrid_ess_back.png` | задня стінка; внизу вхід, пара `+` `−` |
| ✅ `block/inverter_hybrid_ess_left.png` | бік із решіткою, **без клем** |
| ✅ `block/inverter_hybrid_ess_right.png` | бік із решіткою; внизу вихід, пара `L` `N` |
| ✅ `block/inverter_hybrid_ess_top.png` | кришка з тим самим знаком, що й на переді, без дубльованих клем |
| ✅ `block/inverter_hybrid_ess_bottom.png` | основа |
| ✅ `block/transformer_ac_step_down_front.png` | понижувальний трансформатор: осердя, велика й мала котушки, стрілка вниз; внизу вихід, пара `L` `N` |
| ✅ `block/transformer_ac_step_down_back.png` | задня стінка; внизу вхід, пара `L` `N` |
| ✅ `block/transformer_ac_step_down_left.png` | бік із решіткою, **без клем** |
| ✅ `block/transformer_ac_step_down_right.png` | бік із решіткою, **без клем** |
| ✅ `block/transformer_ac_step_down_top.png` | кришка з тим самим знаком, що й на переді, без дубльованих клем |
| ✅ `block/transformer_ac_step_down_bottom.png` | основа |
| ✅ `block/transformer_ac_step_up_front.png` | підвищувальний трансформатор: осердя, мала й велика котушки, стрілка вгору; внизу вихід, пара `L` `N` |
| ✅ `block/transformer_ac_step_up_back.png` | задня стінка; внизу вхід, пара `L` `N` |
| ✅ `block/transformer_ac_step_up_left.png` | бік із решіткою, **без клем** |
| ✅ `block/transformer_ac_step_up_right.png` | бік із решіткою, **без клем** |
| ✅ `block/transformer_ac_step_up_top.png` | кришка з тим самим знаком, що й на переді, без дубльованих клем |
| ✅ `block/transformer_ac_step_up_bottom.png` | основа |

### Генератори

`_back` це клеми, `_front` це панель і розетки. `_side` іде на обидва боки.

| Файл | Що намалювати |
|---|---|
| ✅ `block/generator_hand_crank_front.png` | ручна динамо-машина: стрілковий прилад, **без клем** |
| ✅ `block/generator_hand_crank_back.png` | задня стінка, пара `+` `−` |
| ✅ `block/generator_hand_crank_side.png` | бік із ручкою |
| ✅ `block/generator_hand_crank_top.png` | вал і ручка зверху, без дубльованих клем |
| ✅ `block/generator_hand_crank_bottom.png` | основа |
| ✅ `block/generator_portable_inverter_front.png` | паливний генератор 1,8 кВт, червоний корпус: панель приладів, лампочки не горять, **дві розетки**, без клем |
| ✅ `block/generator_portable_inverter_back.png` | задня стінка, стартер зі шнуром, пара `L` `N` |
| ✅ `block/generator_portable_inverter_side.png` | решітка й вихлопна труба |
| ✅ `block/generator_portable_inverter_top.png` | кришка бака й ручка, без дубльованих клем |
| ✅ `block/generator_portable_inverter_bottom.png` | основа з ніжками |

### Сонячні панелі

Блок має висоту пів блока. Від `_side` видно лише **нижні 8 пікселів**, важливе малювати там. На `_top` біля верхнього краю клема `−`, біля нижнього `+`, обидві зі знаком на рамі або поверх комірок.

| Файл | Що намалювати |
|---|---|
| ✅ `block/solar_panel_monocrystalline_top.png` | майже чорні комірки зі зрізаними кутами, тонкі срібні смужки |
| ✅ `block/solar_panel_monocrystalline_side.png` | рама панелі збоку |
| ✅ `block/solar_panel_monocrystalline_bottom.png` | тильний бік із розподільною коробкою |
| ✅ `block/solar_panel_polycrystalline_top.png` | сині комірки з кристалічним візерунком |
| ✅ `block/solar_panel_polycrystalline_side.png` | рама панелі збоку |
| ✅ `block/solar_panel_polycrystalline_bottom.png` | тильний бік із розподільною коробкою |
| ✅ `block/solar_panel_thin_film_top.png` | рівна темно-бордова поверхня з тонкими лініями |
| ✅ `block/solar_panel_thin_film_side.png` | рама панелі збоку |
| ✅ `block/solar_panel_thin_film_bottom.png` | тильний бік із розподільною коробкою |
| ✅ `block/solar_panel_concentrator_top.png` | чотири круглі лінзи на золотистій рамі |
| ✅ `block/solar_panel_concentrator_side.png` | рама панелі збоку |
| ✅ `block/solar_panel_concentrator_bottom.png` | тильний бік із розподільною коробкою |

### Батареї, стійка й творчі блоки

`_side` іде на всі чотири боки, тому клем на ньому не малювати. На `_top` клема `−` біля верхнього краю, `+` біля нижнього: це єдине місце, де видно полярність.

| Файл | Що намалювати |
|---|---|
| ✅ `block/battery_block_lead_acid_side.png` | свинцевий акумулятор: чорний корпус, пробки |
| ✅ `block/battery_block_lead_acid_top.png` | кришка того самого кольору з клемами |
| ✅ `block/battery_block_lead_acid_bottom.png` | основа |
| ✅ `block/battery_block_lifepo4_side.png` | LiFePO₄: синій корпус, індикатор заряду |
| ✅ `block/battery_block_lifepo4_top.png` | кришка того самого кольору з клемами |
| ✅ `block/battery_block_lifepo4_bottom.png` | основа |
| ✅ `block/battery_block_lto_side.png` | LTO: білий корпус |
| ✅ `block/battery_block_lto_top.png` | кришка того самого кольору з клемами |
| ✅ `block/battery_block_lto_bottom.png` | основа |
| ✅ `block/battery_block_nicd_side.png` | NiCd: помаранчевий корпус |
| ✅ `block/battery_block_nicd_top.png` | кришка того самого кольору з клемами |
| ✅ `block/battery_block_nicd_bottom.png` | основа |
| ✅ `block/battery_block_nimh_side.png` | NiMH: зелений корпус |
| ✅ `block/battery_block_nimh_top.png` | кришка того самого кольору з клемами |
| ✅ `block/battery_block_nimh_bottom.png` | основа |
| ✅ `block/battery_rack_modular_side.png` | відкрита стійка з рядами комірок 18650 |
| ✅ `block/battery_rack_modular_top.png` | кришка того самого кольору з клемами |
| ✅ `block/battery_rack_modular_bottom.png` | основа |
| ✅ `block/creative_generator_side.png` | творче джерело: фіолетовий корпус, блискавка |
| ✅ `block/creative_generator_top.png` | кришка того самого кольору з клемами |
| ✅ `block/creative_generator_bottom.png` | основа |
| ✅ `block/creative_load_side.png` | творче навантаження: червоний корпус, розжарений резистор |
| ✅ `block/creative_load_top.png` | кришка того самого кольору з клемами |
| ✅ `block/creative_load_bottom.png` | основа |

### Комутація

Одна текстура на всі шість граней.

| Файл | Що намалювати |
|---|---|
| ✅ `block/copper_busbar.png` | товста мідна шина з болтами |
| ✅ `block/junction_box.png` (новий опис у 3.5) | сіра розподільна коробка з вводами з усіх боків |
| ✅ `block/knife_switch.png` | рубильник **увімкнений**: мідне лезо зʼєднує обидва контакти |
| ✅ `block/contactor_relay.png` | контактор **розімкнений**: котушка, між контактами щілина |
| ✅ `block/circuit_breaker.png` | автомат **увімкнений**: важіль угорі, зелена мітка |
| ✅ `block/fuse_box.png` | запобіжник **цілий**: скляна трубка з цілою дротинкою |

### Руди

Одна текстура на всі грані. Візерунок зерен однаковий у парі, фон різний: звичайний камінь або глибинний сланець.

| Файл | Що намалювати |
|---|---|
| ✅ `block/ore_bauxite.png` | червоно-бурі зерна бокситу, камінь |
| ✅ `block/deepslate_ore_bauxite.png` | червоно-бурі зерна бокситу, глибинний сланець |
| ✅ `block/ore_galena.png` | сріблясто-сірі кубічні кристали галеніту, камінь |
| ✅ `block/deepslate_ore_galena.png` | сріблясто-сірі кубічні кристали галеніту, глибинний сланець |
| ✅ `block/ore_pentlandite.png` | бронзово-жовті зерна, камінь |
| ✅ `block/deepslate_ore_pentlandite.png` | бронзово-жовті зерна, глибинний сланець |
| ✅ `block/ore_high_purity_quartz.png` | прозоро-білі кристали кварцу, камінь |
| ✅ `block/deepslate_ore_quartz.png` | прозоро-білі кристали кварцу, глибинний сланець |
| ✅ `block/ore_sphalerite.png` | темні медово-коричневі кристали, камінь |
| ✅ `block/deepslate_ore_sphalerite.png` | темні медово-коричневі кристали, глибинний сланець |
| ✅ `block/ore_spodumene.png` | рожево-бузкові видовжені кристали, камінь |
| ✅ `block/deepslate_ore_spodumene.png` | рожево-бузкові видовжені кристали, глибинний сланець |

### Батарейки (предмети)

Циліндри однакового ракурсу, плюсовий контакт угорі. Розрізняти за кольором обгортки й розміром.

| Файл | Що намалювати |
|---|---|
| ✅ `item/battery_18650_li_ion.png` | бірюзова обгортка |
| ✅ `item/battery_21700_high_drain.png` | фіолетова, помітно більша за 18650 |
| ✅ `item/battery_cell_alkaline.png` | AA: чорна з мідним верхом |
| ✅ `item/battery_cell_zinc_carbon.png` | AA: синя з червоним верхом |
| ✅ `item/battery_cell_nimh.png` | AA: зелена |
| ✅ `item/battery_cell_nicd.png` | AA: жовта |
| ✅ `item/battery_cell_lisocl2.png` | оливкова, промислова |
| ✅ `item/battery_coin_cr2032.png` | плоска срібна таблетка зі знаком `+` |

### Злитки й сира руда (предмети)

Злитки у формі ванільного злитка, сира руда у формі ванільного сирого заліза. Зараз усі вони однакові квадрати.

| Файл | Що намалювати |
|---|---|
| ✅ `item/aluminum_ingot.png` | злиток, світло-сріблястий |
| ✅ `item/lead_ingot.png` | злиток, темний синювато-сірий |
| ✅ `item/lithium_ingot.png` | злиток, сріблясто-білий із рожевим відтінком |
| ✅ `item/nickel_ingot.png` | злиток, сірий із теплим відтінком |
| ✅ `item/nichrome_ingot.png` | злиток, сталевий із коричневим відтінком |
| ✅ `item/silver_ingot.png` | злиток, яскраво-білий срібний |
| ✅ `item/zinc_ingot.png` | злиток, синювато-сірий |
| ✅ `item/fuse_alloy_ingot.png` | злиток, матовий темно-сірий |
| ✅ `item/silver_nugget.png` | маленький срібний самородок, форма ванільного самородка, **не** злиток |
| ✅ `item/raw_bauxite.png` | шматок породи, червоно-бурі зерна бокситу |
| ✅ `item/raw_galena.png` | шматок породи, сріблясто-сірі кубічні кристали галеніту |
| ✅ `item/raw_pentlandite.png` | шматок породи, бронзово-жовті зерна |
| ✅ `item/raw_sphalerite.png` | шматок породи, темні медово-коричневі кристали |
| ✅ `item/raw_spodumene.png` | шматок породи, рожево-бузкові видовжені кристали |

### Деталі (предмети)

Кожна деталь має впізнаваний силует.

| Файл | Що намалювати |
|---|---|
| ✅ `item/bms_logic_board.png` | зелена плата з мікросхемою |
| ✅ `item/copper_magnet_wire.png` | котушка мідного дроту |
| ✅ `item/doped_wafer_n.png` | кругла кремнієва пластина, синій відтінок |
| ✅ `item/doped_wafer_p.png` | кругла кремнієва пластина, червоний відтінок |
| ✅ `item/filter_capacitor_electrolytic.png` | циліндричний конденсатор із двома ніжками й світлою смугою |
| ✅ `item/mosfet_power_transistor.png` | чорний транзистор із металевою пластиною й трьома ніжками |
| ✅ `item/photovoltaic_cell.png` | синя сонячна комірка зі срібними смужками |
| ✅ `item/pure_silica_dust.png` | купка білого порошку |
| ✅ `item/rubber_sheet.png` | чорний аркуш гуми із загнутим кутом |
| ✅ `item/schottky_diode.png` | чорний діод зі срібною смужкою, два виводи |
| ✅ `item/silicon_boule.png` | темно-сірий блискучий кремнієвий злиток-циліндр |
| ✅ `item/silicon_wafer.png` | кругла дзеркальна сіра пластина |
| ✅ `item/transformer_core_laminated.png` | Ш-подібне осердя зі сталевих пластин |

## 3. Додати нові

### 3.1. Стани блоків, потрібні зараз

Модель уже підключена. На цих місцях лежать тимчасові копії базової текстури, їх треба замінити. Картинка має відрізнятися від базової **лише станом**: той самий корпус, ті самі кольори.

| Файл | Що намалювати |
|---|---|
| ✅ `block/knife_switch_open.png` | рубильник **вимкнений**: лезо відкинуте, контакти розʼєднані |
| ✅ `block/contactor_relay_closed.png` | контактор **замкнений**: контакти зведені, горить зелена лампочка |
| ✅ `block/circuit_breaker_tripped.png` | автомат **вибитий**: важіль унизу, червона мітка |
| ✅ `block/fuse_box_blown.png` | запобіжник **згорілий**: дротинка розірвана, скло закопчене |
| ✅ `block/generator_portable_inverter_front_running.png` | той самий перед, лампочки світяться, **дві розетки** |

### 3.2. Наступні пристрої

Мультиметр уже в грі. Лампи й електропіч будуть в окремому моді споживачів ([ідея](../wiki/ideas/consumer-mod.md)); до того часу їхні картинки лежать тут, і гра їх не використовує.

| Файл | Що намалювати |
|---|---|
| ✅ `item/multimeter.png` | жовтий мультиметр з екраном і двома щупами |
| ✅ `block/lamp_incandescent.png` | лампа розжарення, вимкнена: скляна колба, темна нитка |
| ✅ `block/lamp_incandescent_on.png` | та сама лампа, світить теплим жовтим |
| ✅ `block/lamp_led.png` | LED-лампа, вимкнена: біла матова панель |
| ✅ `block/lamp_led_on.png` | та сама лампа, світить холодним білим |
| ✅ `block/furnace_electric_front.png` | електропіч 3 кВт, вимкнена: дверцята й темна спіраль |
| ✅ `block/furnace_electric_front_on.png` | та сама піч, спіраль розжарена помаранчевим |
| ✅ `block/furnace_electric_back.png` | задня стінка, клема `L` |
| ✅ `block/furnace_electric_left.png` | бік із решіткою |
| ✅ `block/furnace_electric_right.png` | бік із решіткою, клема `N` |
| ✅ `block/furnace_electric_top.png` | кришка з отворами для тепла |
| ✅ `block/furnace_electric_bottom.png` | основа |

✅ Логотип мода лежить окремо: `src/main/resources/assets/voltcraft/icon.png`, 128×128. Блискавка й мідний кабель, видно й у малому розмірі.

### 3.3. Треба намалювати: батарейки AAA й зарядка

Моделі вже підключені, на цих місцях лежать тимчасові картинки. Клеми за новими правилами з розділу 1; риски входу зарядці не треба.

| Файл | Що намалювати |
|---|---|
| ✅ `item/battery_cell_alkaline_aaa.png` | та сама лужна, що й AA, але тонша й коротша |
| ✅ `item/battery_cell_nimh_aaa.png` | та сама зелена NiMH, що й AA, але тонша й коротша |
| ✅ `block/battery_charger_top.png` | зарядка: чотири гнізда з пальчиковими батарейками, видно згори |
| ✅ `block/battery_charger_front.png` | темний корпус, маленький екран із чотирма індикаторами, гніздо USB |
| ✅ `block/battery_charger_back.png` | задня стінка з решіткою, пара `+` `−` |
| ✅ `block/battery_charger_minus.png` | бік, **без клем** |
| ✅ `block/battery_charger_plus.png` | бік, **без клем** |
| ✅ `block/battery_charger_bottom.png` | основа |

### 3.4. Треба намалювати: трифазні пристрої й блок конденсаторів

Моделі вже підключені, на цих місцях лежать тимчасові картинки. Клеми за правилами з розділу 1.

| Файл | Що намалювати |
|---|---|
| ✅ `block/generator_three_phase_front.png` | паливний генератор 6 кВт: панель із трьома індикаторами фаз, вимкнений, **три розетки**, без клем |
| ✅ `block/generator_three_phase_front_running.png` | той самий перед, індикатори світяться |
| ✅ `block/generator_three_phase_back.png` | решітка вентиляції, чотири клеми `L1` `L2` `L3` `N` |
| ✅ `block/generator_three_phase_left.png` | решітка, без клем |
| ✅ `block/generator_three_phase_right.png` | решітка, без клем |
| ✅ `block/generator_three_phase_top.png` | кришка бака й вихлоп, без клем |
| ✅ `block/generator_three_phase_bottom.png` | основа, без клем |
| ✅ `block/rectifier_three_phase_front.png` | трифазний випрямляч 540 В: вихід, пара `+` `−` |
| ✅ `block/rectifier_three_phase_back.png` | вхід, чотири клеми `L1` `L2` `L3` `N` |
| ✅ `block/rectifier_three_phase_left.png` | корпус, без клем |
| ✅ `block/rectifier_three_phase_right.png` | корпус, без клем |
| ✅ `block/rectifier_three_phase_bottom.png` | корпус, без клем |
| ✅ `block/rectifier_three_phase_top.png` | корпус, без клем |
| ✅ `block/capacitor_bank_front.png` | блок конденсаторів: ряд синіх циліндрів, клема `−` |
| ✅ `block/capacitor_bank_back.png` | ті самі циліндри, клема `+` |
| ✅ `block/capacitor_bank_side.png` | циліндри на всю висоту, без клем |
| ✅ `block/capacitor_bank_top.png` | девʼять круглих кришок із насічкою хрестом |
| ✅ `block/capacitor_bank_bottom.png` | основа |

### 3.5. Треба намалювати: проводка в хаті

Моделі вже підключені, на цих місцях лежать тимчасові картинки. Як це виглядає в грі зараз:

![Проводка](images/wiring.png)

Речі на стіні тонкі, тому гра бере з передньої картинки **лише середину**. Розмір вказано для кожної; усе за її межами гра не показує, його лишити прозорим.

| Файл | Видима частина | Що намалювати |
|---|---|---|
| ✅ `block/junction_box.png` | 10×10 посередині | **перемалювати:** сіра кругла або квадратна коробка з кришкою на гвинтах |
| ✅ `block/light_switch.png` | 10×10 | білий вимикач, клавіша натиснута знизу, вимкнено |
| ✅ `block/light_switch_on.png` | 10×10 | той самий, клавіша натиснута зверху |
| ✅ `block/socket_single.png` | 10×10 | біла розетка: кругле заглиблення, два отвори |
| ✅ `block/socket_double.png` | 14 завширшки, 10 заввишки | дві такі розетки поруч, центри на 3,5 пікселя від середини |
| ✅ `block/extension_lead.png` | 14 завширшки, 6 заввишки | темний подовжувач із чотирма гніздами в ряд |
| ✅ `block/distribution_panel.png` | 14×14 | щиток: сірий ящик, темне вікно для головного автомата вгорі посередині й ряд для трьох автоматів унизу. Самі важелі гра малює окремо |
| ✅ `block/panel_lever_on.png` | уся | важіль автомата увімкнений, зелений |
| ✅ `block/panel_lever_off.png` | уся | важіль вимкнений, червоний |
| ✅ `block/fixture_side.png` | уся | білий пластик, боки розеток і коробок |
| ✅ `block/wire.png` | верхні 2 рядки | **світло-сіра** ізоляція дроту: гра сама фарбує її в червоний, чорний, коричневий, синій чи сірий. Верхній рядок світліший |
| ✅ `block/cable_mains.png` | верхні 2 рядки | біла оболонка силового кабелю, гра її не фарбує |
| ✅ `item/wire_coil.png` | уся | моток дроту, **світло-сірий**, гра його фарбує. Кінець дроту внизу справа лишити прозорим |
| ✅ `item/cable_copper_insulated.png` | уся | лише мідний кінчик дроту поверх мотка, решта прозора |
| ✅ `item/cable_copper_heavy.png` | уся | такий самий кінчик, товщий |
| ✅ `item/cable_silver_precision.png` | уся | срібний кінчик |
| ✅ `item/cable_gold_bus.png` | уся | золотий кінчик |
| ✅ `item/cable_mains.png` | уся | моток білого кабелю, з кінця видно коричневу, синю й жовто-зелену жили |

Після зміни кабелів гра більше не використовує ці файли, їх видалити:

- ✅ `block/cable_copper_heavy.png`
- ✅ `block/cable_copper_heavy_end.png`
- ✅ `block/cable_copper_insulated.png`
- ✅ `block/cable_copper_insulated_end.png`
- ✅ `block/cable_gold_bus.png`
- ✅ `block/cable_gold_bus_end.png`
- ✅ `block/cable_silver_precision.png`
- ✅ `block/cable_silver_precision_end.png`

### 3.6. ✅ Захист від удару струмом

| Файл | Що намалювати |
|---|---|
| ✅ `block/residual_current_breaker.png` | такий самий автомат, як `circuit_breaker.png`, **увімкнений**, але ще з жовтою кнопкою «T» (тест) |
| ✅ `block/residual_current_breaker_tripped.png` | той самий, **вибитий**: важіль унизу, червона мітка |
| ✅ `block/ground_rod.png` | мідний заземлювальний стрижень зверху й збоку: гладка мідь, легка різьба, без літер і позначок. З нього зроблено стовпчик 2×7 пікселів і хомут 4×2, тож дрібних деталей не треба |
| ✅ `item/electrician_gloves.png` | пара товстих помаранчевих гумових рукавиць електрика |

### 3.7. ✅ Прилади, інструменти й верстак

Зараз на цих місцях тимчасові картинки.

| Файл | Що намалювати |
|---|---|
| ✅ `item/clamp_meter.png` | струмові кліщі: червоний корпус з екраном, зверху чорна кільцева «клешня» |
| ✅ `item/oscilloscope_tablet.png` | планшет-осцилограф: темний екран із жовтою хвилею, збоку кнопки |
| ✅ `item/thermal_imaging_camera.png` | тепловізор-пістолет: жовта ручка, екран із фіолетово-жовтою плямою тепла |
| ✅ `item/wire_stripper_pliers.png` | кліщі для зачистки дротів: сталеві губки з вирізами, червоні гумові ручки |
| ✅ `item/fuse_cartridge_10a.png` | скляна трубка-запобіжник зі сталевими ковпачками, **червона** смужка |
| ✅ `item/fuse_cartridge_16a.png` | така сама, **сіра** смужка |
| ✅ `item/fuse_cartridge_32a.png` | така сама, **фіолетова** смужка |
| ✅ `item/fuse_cartridge_64a.png` | більша, керамічна (біла), **мідна** смужка |
| ✅ `block/fuse_box_empty.png` | такий самий, як `fuse_box.png`, але **без трубки**: видно два порожні тримачі |
| ✅ `block/battery_bench_front.png` | дерев'яний верстак спереду: зелений екран, червона кнопка |
| ✅ `block/battery_bench_side.png` | його бік: дошки, без екрана |
| ✅ `block/battery_bench_top.png` | його верх: темний килимок і тримач із батарейкою |

## 4. ✅ Видалено зайві (25 файлів)

Жодна модель їх не використовує. Видаляти лише файли з цього списку. Нові файли з розділу 3.2 теж не використовуються, але їх **не** видаляти.


- ✅ `block/battery_block_lead_acid.png`
- ✅ `block/battery_block_lifepo4.png`
- ✅ `block/battery_block_lto.png`
- ✅ `block/battery_block_nicd.png`
- ✅ `block/battery_block_nimh.png`
- ✅ `block/battery_rack_modular.png`
- ✅ `block/charge_controller_mppt_side.png`
- ✅ `block/converter_dc_boost_side.png`
- ✅ `block/converter_dc_buck_boost_side.png`
- ✅ `block/converter_dc_buck_side.png`
- ✅ `block/converter_eu_side.png`
- ✅ `block/creative_generator.png`
- ✅ `block/creative_load.png`
- ✅ `block/deepslate_ore_high_purity_quartz.png`
- ✅ `block/inverter_grid_tie_side.png`
- ✅ `block/inverter_hybrid_ess_side.png`
- ✅ `block/inverter_modified_sine_side.png`
- ✅ `block/inverter_pure_sine_side.png`
- ✅ `block/inverter_square_wave_side.png`
- ✅ `block/ore_quartz.png`
- ✅ `block/rectifier_active_synchronous_side.png`
- ✅ `block/rectifier_bridge_side.png`
- ✅ `block/regulator_linear_ldo_side.png`
- ✅ `block/transformer_ac_step_down_side.png`
- ✅ `block/transformer_ac_step_up_side.png`


## 5. Перевірка

* ✅ Усі файли з розділів 2 і 3.1 на місці (208 штук), 16×16, із правильними назвами.
* ✅ Файли з розділу 4 видалено.
* ✅ Клеми на реальних гранях нові: 4×4, без рамок і літер, з правильними кольорами, рисками лише на перетворювачах. Зайві верхні дублікати прибрано.
* ✅ Файли з розділу 3.3 намальовано.
* ✅ Команда `./gradlew runData` проходить без помилок. Якщо якоїсь потрібної текстури немає, вона про це скаже.
* ✅ Після `runData` тека `src/main/generated` не змінилася.

**Результат першого проходу:** 221 PNG (220 текстур 16×16 RGBA та іконка 128×128), 25 зайвих текстур видалено. `runData` — BUILD SUCCESSFUL, JDK 21; вміст `src/main/generated` не змінився (Windows показує лише різницю налаштувань кінців рядків). Перевірка вигляду безпосередньо у грі ще не проводилася.

**Результат ревізії:** 104 PNG (96 змінених граней і 8 нових текстур). Поза ділянками старих позначок та нових клем/полярності пікселі на 96 гранях залишено без змін. Перевірено затверджений зразок інвертора. `runData` після ревізії — BUILD SUCCESSFUL, JDK 21; `src/main/generated` без змін. Вигляд у грі ще не тестувався.

**Результат нової ревізії:** 102 текстури перевірено (74 перемальовано; 28 граней уже мали правильний вигляд), 8 застарілих кабельних PNG видалено. Перевірка 16×16 RGBA та передбачених прозорих областей пройдена. runData — BUILD SUCCESSFUL, JDK 21; src/main/generated без змін. Вигляд у грі ще не перевірено.

**Результат розділу 3.6:** 4 текстури 16×16 RGBA готові, прозорість і посилання моделей перевірено. Код, JSON і `src/main/generated` не змінено. Перевірка у грі ще не проводилася.

**Результат розділу 3.7:** 12 текстур 16×16 RGBA, прозорість і назви перевірено, код та JSON не змінено. Вигляд у грі ще не тестувався.
