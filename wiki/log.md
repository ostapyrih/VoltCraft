## [2026-12-08] fix | Phase 6.5: breaker/fuse protection, GameTests in CI, six red GameTests fixed

* **Protection:** `CircuitBreakerBlockEntity` (32 A, magnetic 10×, thermal ~3.3 s at 2×) and `FuseBoxBlockEntity` (30 A, ~11 s at 60 A) attach to the kernel and trip/blow on overcurrent. Unused knife switch, contactor, busbar and junction box BEs/elements removed. Old placed breakers/fuse boxes need re-placing.
* **CI:** new `gametest` job runs `./gradlew runGameTest`; 34/34 GameTests green, none skipped.
* **Root causes of the six red GameTests:**
  1. `ChargeControllerBlockEntity.getUpstreamAvailableSolarWatts` looked the island up by block position (never a node key), so only a touching panel counted. Now keyed on the input (+) terminal node. Parallel tests recalibrated to the irradiance model (~290 W per MONO-400W at noon).
  2. Generator rig: LOAD3's (+) terminal sat on `DIRECT_PLUS_MID`, so the "pure-cable" cut never isolated LOAD2. LOAD3 moved one level up on riser cables.
  3. `testBatteryRemovedFeedsLoadDirectly`: logged Newton iterations showed a limit cycle around the converter input's constant-power vMin (1 V) with the solar node collapsed to ~1 V; the failed iterate was saved as the next warm start, so it never recovered. Converter input floor is now its UVLO voltage (`0.9 × minVin`), and a failed solve retries once with constant-power loads stamped as current draws (fixed-point iteration, which only settles on the stable root).

## [2026-12-08] plan | Roadmap consolidated; switchgear protection decision

* **User directive:** reconcile the original plan with what grid-rehaul actually built; change the plan first, code after.
* **Findings:** circuit breaker and fuse box never trip/blow on overcurrent (`trip()` / `blow()` have no callers; their block entities are registered but never created); no survival consumers besides the Energy Bridge; `AGENTS.md` laws and root `core-idea.md` still described `ElectricalGrid`; GameTests are excluded from CI.
* **Decision (Ostap, 2026-12-08):** protection only on breaker + fuse box via `KernelAttachedBlock` BEs; knife switch, contactor, busbar, junction box stay passive nodes and their unused BEs/elements will be removed.
* **Plan changes:** `implementation-plan.md` now opens with a roadmap table (1–6 + rehaul done, 6.5 stabilisation now, 7 consumers next, 8 tools queued — formerly 7). `AGENTS.md` Laws #1/#3/#4/#6 rewritten for the kernel; fire on overcurrent marked deferred. Root `core-idea.md` is a pointer to `wiki/core-idea.md`; duplicate root `llm-wiki.md` removed (`raw/llm-wiki.md` kept). Absolute `file:///home/...` links made relative. `switchgear.md` status and `KernelAttachedBlock` javadoc corrected.
* **No behaviour change** in this entry; code follows in Phase 6.5 PRs.

## [2026-10-04] assets | Overhauled pixel-art textures for all 11 electronic & semiconductor components

* **User directive:** in creative tab "Electronics & Components" (`COMPONENTS_GROUP`), battery cells already have proper textures, but component items had 3-color generic rounded square placeholders.
* **Component Texture Assets Crafted (16x16 PNG with full RGBA pixel art):**
  1. `silicon_boule.png`: Czochralski single-crystal silicon ingot with seed pulling neck, widening shoulder cone, metallic gunmetal body with rotational striations, specular gleam, and tapered tail.
  2. `silicon_wafer.png`: Mirror-polished circular semiconductor wafer with SEMI orientation flat at bottom and diagonal mirror sheen beam.
  3. `doped_wafer_p.png`: Boron/redstone-doped circular wafer with SEMI flat, iridescent ruby-rose sheen, and etched photolithographic microchip die grid.
  4. `doped_wafer_n.png`: Phosphorus/glowstone-doped circular wafer with SEMI flat, iridescent golden-amber sheen, and etched photolithographic microchip die grid.
  5. `photovoltaic_cell.png`: Monocrystalline chamfered pseudo-square solar cell wafer in deep photovoltaic blue with 2 vertical silver busbars, horizontal contact fingers, and solder contact pads.
  6. `mosfet_power_transistor.png`: TO-220 power package with metallic heatsink tab & central mounting hole, molded black epoxy body with laser part marking, and 3 pins (Gate, Drain, Source).
  7. `schottky_diode.png`: Axial DO-201 power diode in 45° dynamic diagonal orientation with smooth black cylindrical epoxy body, distinct silver cathode band, and tinned metal wire leads.
  8. `filter_capacitor_electrolytic.png`: Radial electrolytic can capacitor with scored aluminum relief vent top, royal blue sleeve, negative polarity stripe with minus markings, and 2 unequal wire leads (cathode shorter, anode longer).
  9. `copper_magnet_wire.png`: Industrial spool of enameled magnet wire with dark flanges, glossy wound reddish-copper coil, and loose unwinding wire strand.
  10. `transformer_core_laminated.png`: Symmetrical silicon-steel laminated EI transformer core with 2 hollow window openings, horizontal plate lamination sheets, and corner bolt rivets.
  11. `bms_logic_board.png`: Tab icon green FR4 solder-mask PCB with gold ENIG edge terminal pads (B+/B-, P+/P-), central QFN microcontroller with silver pin frame, SMD MOSFET switches, and gold traces.
* **Verification:** Built cleanly, all unit and system tests pass (`./gradlew test`).

## [2026-10-03] docs | Grid-rehaul reconciliation: README + wiki + docs/kernel aligned with kernel islands

* **Scope:** documentation only, no `.java` touched (`git status` shows only `Readme.md`, `wiki/*`, `docs/kernel.md`).
* **Re-audit (all numbers from code):** 56 blocks (`VoltcraftBlocks`: 56 `public static final Block ... = register(` fields), 91 items (`VoltcraftItems`: 56 `registerBlockItem` fields + 35 `registerItem` fields), 19 `BlockEntityType`s (`VoltcraftBlockEntityTypes`: 19 `public static final BlockEntityType` fields — banner previously said 13), 103 generated recipes (`src/main/generated/data/voltcraft/recipe/*.json`: 57 `crafting_shaped`, 10 `crafting_shapeless`, 18 `smelting` + 18 `blasting`), 3 item groups (`VoltcraftItemGroups`), 5 `DataComponentTypes` (`VoltcraftDataComponents`); 9 `ConductorType`s, 11 `BatteryChemistry` entries, 4/5/4 converter/inverter/solar-panel types.
* **Kernel constants from `GridConstants.java`:** `DT = 0.05`, `NEWTON_TOL = 1e-6`, `NEWTON_MAX_ITER = 40`, `NEWTON_MAX_STEP = 50.0`, `NEWTON_RESIDUAL_FLOOR = 1e-10`, `LINEAR_RESIDUAL_TOL = 1e-9`, `AMBIENT_C = 20.0`, `AC 50 Hz` (`2π·50`); conductor floor `1e-4 Ω` on `ElectricalKernel`. `KernelSolveResult` has 7 components.
* **Fixes:** `Readme.md` simulation section rewritten (phasor/islands/kernel/MPPT foldback/EU bridge) + architecture/API/test/layout stale refs removed; `wiki/index.md` banner re-dated 2026-09-28 → 2026-10-03 with 19 BETs + kernel-island note; `wiki/core-idea.md` §3/§5 rewritten (islands, omega policy, Thevenin/converter elements, cables-only persistence, ✅/⚠️/❌ tags incl. stale `KernelAttachedBlock` javadoc); `wiki/implementation-plan.md` grid-rehaul section added + MNA line marked historical; `docs/kernel.md` GMIN-shunt fiction replaced with the shipped per-component unit-row reference (no `GMIN` exists in code).

## [2026-10-03] tests-only | Gen+EU crookedness + MPPT minus: research and catching tests (no production changes)

* **User directive:** verify the tests honestly (gen+EU misbehaves in-game), research gen+EU operation,
  cover with tests so bugs get caught; MPPT minus disconnect still charges — catch that too.
  Explicitly: no production fixes, tests only.
* **Findings & new GameTests (all in-engine, real blocks):**
  1. **`testGenEuOverloadCooks` (FAILS as intended):** 1500W + 1000W direct + EU bridge on an 1800W
     generator. AVR sags the bus to ~152V (its cap holds, generator fine), but the EU bridge on the
     brownout bus accumulates ~nothing (32E trickle) while staging full 805W charge demand:
     `input=805.0W at Vin=151.71V, stored=32E, temp rising`. Catches the missing brownout derate
     (demand-shed): the bridge cooks itself instead of waiting out the sag.
  2. **MPPT minus matrix (all radial cases stop correctly, locked):** output-minus and input-minus
     disconnect-resume GameTests (mirror unit T21/T22) green — a radial minus cut always isolates
     (kernel port isolation is airtight: decoupled stamps admit no sneak path). Mesh behavior
     documented by `testMeshedMinusCarriesThroughCut` (tap cut on a looped rail feeds around it —
     this is almost certainly the in-game "minus cut but current flows": the cut did not isolate).
     Touching bare terminals conduct via terminal-link (0.1mΩ) — same answer for packed builds.
  3. **`testBatteryRemovedFeedsLoadDirectly` (FAILS as intended):** battery block removed, MPPT must
     feed 100W load alone. Catches a solver-robustness gap: without the battery's linear shunt Newton
     stalls intermittently and telemetry freezes mid-ramp — proven by KCL violation in live telemetry
     (`MPPT Pout=17.42W vs load 100.0W`, impossible on a converged solve). Also found while writing it:
     cutting the (0,1,5) mesh node darkens the whole bus instead of isolating the bank (test uses
     block removal, the honest battery-off procedure).
  4. **Touching layout (`testSharedPlusTapCutKeepsCharging`, green):** per player screenshot (panels
     packed against the MPPT): the (2,1,2) cable sits on a node SHARED by solar-plus and MPPT-in-plus
     terminals, so cutting it removes the visual only and charging continues — correct direct-join
     physics, not a sneak. Radial minus cuts (output/input tap) do isolate (locked green). Mesh cuts
     feed around (documented green). I.e. "minus cut but current flows" happens iff the cut did not
     isolate (shared node / terminal-link touch / looped return / wrong wire).
  4. **Stiff-source two-phase test** (hotter source on the output bus): early idle ~0A (backfeed
     blocking holds in-engine), late mismatch-trip on sustained wrong-bank voltage. Plus parallel
     second-battery health test and an EU live-feed buffer-growth assert.
* **Verification:** `runGameTest` 24/26 (only the two intended catches fail); unit suite 194/195
  (only the pre-existing T11 EU-cook catch fails). Zero production diffs this session (3 test files).

## [2026-10-02] fix | Player-reported: MPPT backfeed, MPPT minus behaviour, EU buffer never fills + overheat

* **User reports (in-game):** (1) second battery on the MPPT output bus: GUI shows 28.1 V / 7.71 A /
  0.0 W — current flows backwards with power clamped to zero (dishonest telemetry); (2) MPPT minus
  disconnect: current keeps flowing — catch both with tests; (3) generator-fed EU bridge: internal
  buffer never fills, only the total counter grows, bridge overheats.
* **Root Causes & Fixes (production):**
  1. **MPPT backfeed** (`ChargeControllerBlockEntity`): bidirectional Thevenin output sinks pack
     current whenever the bus outranks the charge target; telemetry clamps negative power to 0,
     producing the 0 W-at-7 A lie. Fix: ideal-diode OR-ing — CV mode stages
     `max(E_CV, V_bus)` (lagged one tick like all staging; stable, no loop), so a hotter bank leaves
     the charger idling at ~0 A with honest zeros. CC engages on signed forward current only
     (magnitude-based engage latched the limiter on reverse transients into an over-unity leak);
     short-guard and mismatch-trip take precedence appropriately. Caught by unit T20 (7S bank vs
     12V MPPT: 15.7 A sink → 0.003 A) and a two-phase GameTest (idle-then-trip on a stiff bus).
  2. **EU buffer/thermal** (`EuConverterBlockEntity`): conversion accumulated into a logic-side counter
     that the vanilla tick clobbered back to the (always-zero) TR buffer level every tick — buffer never
     filled, demand never tapered off 805 W, all 805 W became heat → overheat trip. Fix: converted
     energy lands in the TR storage (single source of truth, capacity-clamped); logic counter mirrors
     it. Buffer fills in ~312 ticks, demand tapers to ~5 W, generator unloads, peak ~74 °C. Caught by
     unit T10 (fill + taper + thermal + dark branch) and a buffer-growth assert in the live-feed GameTest.
  3. **Double-ticked discrete phase** (new `simulation/grid/ElectricalTickDedupe.java`): every grid BE ran
     `tickElectrical` twice per server tick (vanilla block ticker + kernel pre-tick), doubling all counters
     (absorption/float timeouts and debounce windows halved, thermal/energy meters doubled). Exactly-once
     claim per (block, world-tick), world-free harnesses unaffected. Base converter staging split into
     guard-wrapper + `doTickElectrical` so overrides route correctly (a naive guard in both silently
     skipped base staging entirely — caught immediately by 5 baseline GameTest failures).
* **Tests:** unit T20 (backfeed), T21/T22 (MPPT output/input minus disconnect — both already clean,
  kept as regression locks), unit T10 (EU buffer/taper/thermal); GameTests: EU live-feed buffer assert,
  MPPT output/input minus disconnect-resume, parallel second battery health, stiff-source blocking +
  late mismatch-trip two-phase, registration-retry helper for placed test blocks. Full unit suite green,
  `runGameTest` 22/22 green three consecutive runs.
* **Wiki:** `generation/solar-panels.md` (backfeed blocking), `conversion/power-converters.md` §4.3
  (single source of truth), `tools/creative-testing.md` (dropout/open-port, earlier).

## [2026-10-02] fix | GameTest failures: architectural root causes (BMS latch, MPPT traps, EU dead seam, generator no-limit, shorted test rig)

* **User Directive:** GameTests catch interesting bugs — fix them architecturally (root causes, not surface patches).
* **Failures in (`runGameTest`, 6/18):** BMS latched open (3 solar tests), MPPT pinned ~0 V / Pout 0–7 W (T18),
  heavy-load cold-start BMS trip, EU bridge 0 W demand on live feed (2 tests), generator serving 2500 W
  silently (no surge cap), cable-churn BMS latch.
* **Root Causes & Fixes (production):**
  1. **BMS false-trip latch** (`BatteryBlockEntity`, `BatteryRackBlockEntity`): protection tripped on
     terminal undervoltage including pre-bootstrap 0 V telemetry and load-induced sag, then could never
     reclose (open terminal follows the dead bus). Now depletion-anchored: healthy SoC-based pack EMF
     forces closed/reclose (black-start capable); terminal-based `bmsNext` applies only when EMF itself
     is below recovery (true depletion); overtemperature still forces open. `bmsNext` contract unchanged.
  2. **MPPT foldback trap** (`ChargeControllerBlockEntity`): output foldback capped EMF from live bus
     voltage, ratcheting collapse to ~0.1 V with no recovery, and the rating foldback had no bootstrap
     gate. Both gated on a formed rail; plus CC/CV regulation (deadband latch + debounced headroom
     release), solar current ceiling keyed on the CV target (lagged-bus keying overshoots on rising bus),
     cable-compensated charge voltage (+0.3 V current-gated headroom + contraction-limited lagged comp),
     absorption-exit debounce (40 ticks) in `MPPTLogic`, mismatch-trip debounce (20 ticks), FLOAT
     re-bulk on charge opportunity (a float-stranded charger with the follow pinning EMF at the bus
     could never recover).
  3. **EU bridge dead seam** (`EuConverterBlockEntity`): `onPowerReceived` was never called, so charge
     demand sat at 0 W forever. Measurement seam wired into `tickElectrical` (input power/current from
     staged demand, frequency from island omega, demand/thermal update); vanilla `tick()` keeps only TR
     moves + hands over moved volume.
  4. **Generator prime-mover limit** (`GeneratorElement.stageEmf`, BE staging): ideal 230 V source served
     any overload silently. Staged EMF holds nominal within surge current, sags to
     `surgeI * R_load` under overload (resistance-keyed: one-step contraction, no limit cycle).
  5. **Open-ported load Newton stall** (`ElectricalElement.requiresReturnPath`, kernel shorting/zeroing
     mirroring the 4-terminal convention): single-wire-cut constant-power loads stalled Newton (40 iters,
     residual floor) freezing telemetry at pre-fault values; now stamp open, telemetry settles 0 W.
  6. **Load brownout dropout** (`CreativeLoadBlockEntity`, staged flag 6 V/10 V hysteresis, P/I modes):
     source-limited rails spiraled into collapse instead of honest hiccup (Law #6 brownout→halt).
  7. **Warm-start across rebuilds** (`GridManager.rebuildIslands`): solved voltages snapshot by position
     and re-staged as new kernels' initial iterate (unknown nodes take island mean), gated on islands
     that retain an active source (seeding a sourceless island sustains phantom nonzero equilibria —
     caught as a hot-swap/fuel-exhaustion regression); rebuilds no longer throw Newton back to the
     loads-open bias lottery.
  8. **AC load nominal fixed 230 V** (`CreativeLoadLogic`): measured-following nominal turned AC loads
     into disguised constant-power, defeating source current limiting; fixed-R is correct resistive physics.
* **Test-harness/spec corrections (not production):** `GameTestCircuitBuilder` output bus was hard-shorted
  (both rails through x=0 column + adjacent cross-net pairs; battery dumped ~940 A into 6.6 mΩ) — rewired
  to provably separated rails (battery moved to (0,1,6), minus rail hops the gap at y=2/y=3); unit T15
  cold-start circuits use heavy copper like the rig (thin wire caps that run at ~930 W Pmax — physically
  undeliverable); T17 cuts the minus rail (a single (+) cut on a ring bus islands nothing); gen
  two-loads test uses 500 W + 400 W (the working EU bridge legitimately draws ~805 W beside them);
  two `SolarAndGenerationPhysicsTest` absorption-exit cases loop past the new 40-tick debounce.
* **Tests & Verification:** full unit suite green (190+); `runGameTest` **22/22 green, three
  consecutive runs** (was 12/18 at start).
  Wiki pages updated: `generation/solar-panels.md` (CC/CV, compensation, debounce),
  `generation/generators.md` (AVR droop), `storage/battery-blocks.md` (BMS philosophy),
  `conversion/power-converters.md` §4.3 (EU seam), `tools/creative-testing.md` (dropout/open-port).

## [2026-09-30] fix | MPPT power output foldback, Newton solver convergence lockup, and single-wire return path verification

* **User Directive:**
  1. Fix MPPT output showing >400W (e.g. 500W–600W+) on a 400W solar panel when connected to a 12V battery and a parallel 2500W load.
  2. Fix circuit lockup/freeze: turning off the 2500W load dropped telemetry to 30W, but turning it back on caused it not to draw any load (0W) until the MPPT was disconnected.
  3. Fix MPPT operating when only the solar panel positive wire (`+`) or negative wire (`-`) was connected without a return wire.
* **Root Causes & Physics Solved:**
  1. **MPPT Power Overdemand & Output Foldback:**
     - In `ConverterElement.stamp`, MPPT output was stamped as an unconstrained Thevenin source ($R=0.05\,\Omega, V_{\text{emf}}=14.4\,\text{V}$). Under heavy parallel load on a 12V bus, current soared to $>50\,\text{A}$ ($>600\,\text{W}$). `AbstractPowerConverterBlockEntity.tickElectrical` previously staged upstream demand as $P_{\text{out}} / \eta + 2.0\,\text{W}$ without capping to available solar generation ($P_{\text{solar}}$), demanding impossible power from a 400W panel.
     - Demanding a 600W constant-power load on a 400W source has no real mathematical solution. Newton-Raphson in `ElectricalKernel.solve()` diverged (`converged = false`), which caused `ElectricalKernel.tick()` to skip element state/telemetry integration, freezing the 2500W load telemetry at 0W until the MPPT was detached.
     - Fixed in [`ChargeControllerBlockEntity.java`](../src/main/java/com/ostapyrih/voltcraft/block/entity/generation/ChargeControllerBlockEntity.java):
       - Dynamically fold back output EMF: $P_{\text{out,max}} = P_{\text{solar}} \times \eta$, $I_{\text{max}} = \min(60\,\text{A}, P_{\text{out,max}} / V_{\text{bus}})$, $V_{\text{target}} = \min(V_{\text{absorption}}, V_{\text{bus}} + I_{\text{max}} \cdot R_{\text{source}})$. Heavy parallel loads now draw extra current from the battery instead of collapsing the solar panel.
       - Clamped `stagedInputDemandWatts` to `availSolar`.
  2. **Topological Return Path Verification (Single-Wire Phantom Current):**
     - When only one wire was connected between a solar panel and MPPT, the internal admittances formed an open chain. In MNA, grounding an arbitrary node in that component destroyed current conservation on Norton injections, driving phantom current through the ground reference.
     - Added `hasReturnPath(termA, termB, excludeElementIndex, excludePort)` in [`ElectricalKernel.java`](../src/main/java/com/ostapyrih/voltcraft/simulation/grid/ElectricalKernel.java) to verify topological return circuits. If a 4-terminal converter's input port has no closed return path, Port 0 degenerates its stamp and clamps input voltages and currents to 0.0, strictly enforcing cut-set laws.
* **Tests & Verification:**
  * Added `testMPPTOutputFoldbackUnderHeavyParallelLoad` in [`AdapterConvertersTest.java`](../src/test/java/com/ostapyrih/voltcraft/simulation/grid/AdapterConvertersTest.java).
  * Full test suite green (162/162 tests pass cleanly).

## [2026-09-27] refactor | EU converter rebranded to standard E energy bridge

* **User Directive:** No new block. Change EU converter to a standard every mod can use.
* **Decision:** Wire protocol stays TeamReborn Energy API — it IS the standard Fabric energy transport (FE has no API on Fabric; interop mods bridge 1 E ≈ 1 FE). Dropped IC2-specific EU branding: block/item renamed to `Rotary Energy Bridge (230V AC to E)`, HUD labels EU→E (also fixed stale 100W spec label to 25W). Registry IDs (`converter_eu`) and class names unchanged for save/API compat.
* **Tests & Verification:** `EuConverterTest` + `RecipeValidationTest` green; datagen rerun for lang.

## [2026-09-27] fix | EU converter retuned 100W to 25W per EU/t

* **User Directive:** Downgrade conversion from 100W to 25W per EU/t. Fixes 1500/3000W inverter brownout oscillation.
* **Root Cause:** Empty buffer demanded 3205W (`32*100+5`), exceeding 1500/3000W inverter ratings, causing V sag below 207V and accumulator reset loop. New empty-buffer demand is 805W (`32*25+5`), fits all inverters; 5000W unit now runs cooler.
* **Changes:** `EuConverterLogic.WATTS_PER_EU_TICK` 100.0 -> 25.0; updated `EuConverterBlock`, `EuConverterBlockEntity` javadoc, `EuConverterTest` expectations (25W->1EU, 800W->32EU, 805/1055/130W demand), `wiki/implementation-plan.md`.
* **Tests & Verification:** `EuConverterTest` green (9/9).

## [2026-09-27] feat | Rotary EU Converter (230V AC to EU interop)
* **User Directive:** Add block for 230V AC to EU conversion where 100W continuous converts to 1 EU/tick (TeamReborn Energy API / TechReborn interop). Strictly only 230V AC must convert.
* **Architecture & Physics:**
  1. **Strict 230V AC Input Gate:**
     * AC input port is exclusively located at the rear face (`facing.getOpposite()`).
     * Grid frequency must satisfy $f \ge 40.0\,\text{Hz}$. DC waveforms ($f = 0\,\text{Hz}$) immediately drop power conversion to 0 EU and display `DC REJECT`.
     * Input voltage operating window: $207.0\,\text{V} \le V \le 253.0\,\text{V}$ (nominal 230V $\pm 10\%$). Brownouts ($V < 207\,\text{V}$) yield 0 EU. Overvoltage ($V > 253\,\text{V}$) activates surge trip latch and blocks operation until reset.
  2. **Physical Conversion Math & Buffering:**
     * Conversion formula: $P_{\text{delivered}} / 100.0$ EU/tick.
     * Fractional accumulation handles fractional power across game ticks.
     * Dynamic upstream power demand: $P_{\text{demand}} = (E_{\text{needed}} \times 100.0) + 5.0\,\text{W}$ where needed EU considers downstream load and buffer deficit.
     * Buffer capacity of 10,000 EU with up to 512 EU/t extraction on non-input faces via `team.reborn.energy.api.EnergyStorage`.
  3. **Decoupled Simulation Engine (`EuConverterLogic`):**
     * Simulation logic cleanly decoupled from Minecraft registry lifecycle, enabling comprehensive JUnit test coverage without game bootstrap overhead.
  4. **Dedicated Telemetry GUI (`EuConverterScreen`):**
     * Industrial slate HUD rendering real-time AC input metrics ($V, I, P, f$), conversion status LEDs (`CONVERTING`, `DC REJECT`, `BROWNOUT`, `TRIPPED`, `STANDBY`), buffer gauge, and trip reset controls.
  5. **Crafting & Datagen:**
     * Added recipe using Gold Bus Cable, Power MOSFET, Laminated Transformer Core, Heavy Copper Cable, Iron, and Redstone. Generated all blockstates, models, loot tables, and recipe JSONs.
* **Tests & Verification:**
  * Added `EuConverterTest` covering 100W->1EU/t, 3200W->32EU/t, DC waveform rejection, brownout rejection, overvoltage surge trip, buffer replenishment, and energy extraction. Full suite green (91/91 tests pass).

## [2026-09-27] fix | MPPT parallel battery isolation, 0W solar phantom current elimination & battery bank presets
* **User Directive:**
  * Fix MPPT acting as a voltage source in parallel with batteries and combining EMF/voltage with battery to downstream inverters.
  * Fix changing target voltage presets on MPPT doing nothing.
* **Root Causes & Physics Solved:**
  1. **Phantom 60A Output Current at 0W Solar:**
     * `calculateAvailableOutputCurrent()` previously defaulted to `60.0A` when `availSolar == 0.0` or `inputVoltage <= 1.0`, effectively acting as a permanent 60A phantom power source when unpowered or at night. Fixed: now strictly returns `0.0` Amperes when unpowered or when no solar power is generated.
  2. **Thevenin EMF Bus Inflation on Battery Rails:**
     * When MPPT was connected in parallel with a battery, stamping the MPPT as a 28.8V/57.6V Thevenin source with 0.05Ω internal resistance distorted Pass 1 of the MNA solver, inflating the DC bus voltage and presenting combined artificial voltage/currents to downstream inverters.
     * Fixed: In `ElectricalGrid.java`, non-storage sources with `avail <= 1e-4` (unpowered/night MPPT, tripped converters) are stamped as open circuits (`openSources`), preventing reverse drain or forward leakage.
     * In Pass 2, when `isCurrentRegulated()` is active (e.g. MPPT in Bulk mode injecting available solar power), the MNA corrector stamps it as an ideal current source ($I = \frac{P_{\text{solar}} \times \eta}{V_{\text{bus}}}$). The battery terminal voltage is preserved strictly according to Ohm's law ($V_{\text{bus}} = V_{\text{ocv}} + (I_{\text{solar}} - I_{\text{inverter}}) \cdot R_{\text{battery}}$) without artificial EMF inflation.
  3. **MPPT Voltage Preset Delegation & Multi-Stage Charging:**
     * `AbstractPowerConverterBlockEntity.propertyDelegate.set` previously directly wrote to `targetOutputVoltage`, bypassing polymorphic setters. Changed to `setTargetOutputVoltage(value / 10.0)`.
     * In `ChargeControllerBlockEntity`: `computeOutputVoltage` now checks downstream storage presence. When standalone without batteries, it regulates directly to the chosen preset (12V, 24V, 48V). When connected to a battery bank, it applies 3-stage charging (Bulk/Absorption/Float) matched to the selected nominal bank.
     * Added battery voltage mismatch protection (`isBatteryVoltageMismatch`): if user sets 12V MPPT preset on a 24V/48V battery bank, the controller safely trips offline and delivers 0A instead of damaging batteries or blowing back into solar panels.
  4. **MPPT Charger Screen UI:**
     * Assigned `ChargeControllerBlockEntity.getTypeKind()` to `ConverterScreenHandler.TYPE_CHARGE_CONTROLLER` (4).
     * `ConverterScreen` now displays `[12V Bank]`, `[24V Bank]`, and `[48V Bank]` buttons with active selection highlight (`► 24V Bank ◄`), header title `Battery Bank: %dV Nominal Bank`, and system moniker `MPPT Charger`.
* **Tests & Verification:**
  * Added unit tests in `CircuitDynamicsRealismTest`:
    * `testMpptZeroSolarProducesZeroCurrentAndNoVoltageInflation`: verifies MPPT produces 0A and inverter draws 100% from battery without voltage distortion.
    * `testMpptControlledCurrentInjectionDoesNotDistortBatteryBusVoltage`: verifies MPPT current injection charges battery per $V_{\text{ocv}} + I \cdot R_{\text{int}}$ without jumping to absorption EMF.
  * All 82 test cases pass cleanly (100% green).

## [2026-09-28] audit | Full codebase-vs-wiki reconciliation (56 blocks / 91 items / 103 recipes)

* **Scope:** Exhaustive diff of `src/main/java`, `src/client/java` (datagen), `src/main/generated`
  (recipes, models, lang, loot) against all 13 wiki content pages. No code changed; wiki only.
* **Inventory established:** 56 blocks (`VoltcraftBlocks.ALL_BLOCKS`: 12 ores, 9 cables, 6 switchgear,
  6 BESS, 4 DC-DC, 2 transformers, 2 rectifiers, 5 inverters, 1 energy bridge, 7 generation, 2 creative);
  91 items (56 block-items + 35 standalone: 5 raw, 8 refined, 3 alloy/polymer, 5 semi, 6 discrete, 8 cells);
  13 `BlockEntityType`s (cables/switchgear/ores have none by design); 103 generated recipes
  (57 shaped, 10 shapeless, 18 smelting + 18 blasting); 3 item groups; 5 `DataComponentTypes`.
* **Fixes applied per page:**
  * `conductors/cables.md`: replaced $\rho$-matrix with exact `ConductorType` $R_0$/block, $\alpha$,
    $I_{\max}$, insulation/melt temps, shock/insulated flags + thermal mass/cooling; bare Cu yield
    12x→**6x** (single-row `CCC`); steel-typo fix; superconductor ∞A/quench→**100 kA** Nether-Star recipe;
    fuse/graphite/contact-shock marked design-only.
  * `materials/ores.md`: vein ranges→exact sizes (8/7/6/5/6/6) + veins/chunk; **no biome filter**
    (`BiomePlacementModifier.of()` all-biomes); removed galena silver-nugget bonus (loot drops raw only);
    smelting section rewritten (36 furnace/blast JSONs, 0.7 XP, reversible 9x silver, 0.35 XP rubber);
    nichrome 5x→**2x** (Ni+Fe), fuse alloy 3x→**2x** (Pb+Zn), rubber shapeless coal/charcoal 2x variants.
  * `materials/electronic-components.md`: boule coal-only (no charcoal/furnace variant); wafer =
    boule+iron_ingot 8x (no saw/durability); doped wafers shapeless no-nugget (redstone/glowstone);
    PV/MOSFET/schottky/cap/BMS patterns corrected to exact JSON keys; schottky $0.3\text{V}$→code $0.7\text{V}$/diode.
  * `generation/solar-panels.md`: thin-film corrected to **70 V/3.57 A/88 V/4.0 A**, poly $I_{sc}$ 10.2→**10.1 A**,
    CPV $V_{oc}/I_{sc}$→**60 V/15.0 A**; exact weather factors (CPV 0 in rain, thin-film 0.40/0.20);
    exact temp coefficients; MPPT P&O + absorption 14.4 V/float 13.6 V per 12 V, 1200-tick timeout,
    0.2 A exit, presets + mismatch bands, 0 A-at-0 W, 2 W housekeeping.
  * `generation/generators.md`: hand crank decay 0.94→**0.97**, +0.35/crank, EMF $= v \times 13.8\text{ V}$,
    $R_{int} = 0.15\,\Omega$, exact back-EMF damping, exhaustion confirmed, ratchet sound marked spec-only;
    portable fuel rewritten as generic `FuelRegistry` ticks (examples, not constants), $R_{int}$/surge/eco-throttle.
  * `storage/electrochemistry.md`: chemistry tables replaced with exact `BatteryChemistry` values
    (V windows, mAh, C-rate/max A, $R_{int}$, runaway $T$, cycles); Na-S/VRFB/Ag₂O/Hg marked design-only;
    `DataComponentTypes` corrected to 5 (incl. `battery_bay`, `battery_cell_chemistry`).
  * `storage/battery-items.md`: per-cell $R_{int}$/C-rate/cycles/runaway added; all 8 recipes replaced
    with exact `ACA/LSK/AIA`-style patterns; `maxCount = 16` + runaway explosion noted.
  * `storage/battery-blocks.md`: exact series/parallel configs + computed V/Ah/kWh/cycles
    (LFP 15S1P 48 V/100 Ah/4000 cyc; Lead 6S1P 12 V/120 Ah/500; LTO 10S1P 24 V/60 Ah/15000;
    NiMH 20S20P 50 Ah/800; NiCd 20S25P 30 Ah/1000); rack 16 bays; AC-abuse temps marked spec-only.
  * `conversion/inverters.md`: new exact `InverterType` table (THD/eff/W) + 12/24/48 V UVLO/OVP modes;
    all 5 recipes replaced with exact JSON patterns (old transformer-core/comparator/steel text removed).
  * `conversion/power-converters.md`: new exact `ConverterType`/`TransformerType`/`RectifierType` tables;
    LDO shapeless-2x→**shaped 1x** (`AAA/RMR/CEC`); all 8 recipes replaced with exact patterns
    (incl. rectifier_bridge `RDR/DED/CDC` correction); new §4.3 documents `converter_eu` Energy Bridge
    (25 W→1 E/t, 10 kE, 512 E/t, 207–253 V / ≥40 Hz, trip/thermal latches, `GMG/TLT/IRI` recipe).
  * `conductors/switchgear.md`: implementation banner (6/6 blocks, no BE, no `fuse_cartridge_*` items,
    amp ratings spec-only); junction/knife/fuse/breaker/contactor patterns verified (contactor uses
    laminated core + repeater; fuse box uses `fuse_alloy_ingot`).
  * `tools/instruments-and-safety.md`: ❌ banner — **0 tool items implemented** (Phase 7 QUEUED); page kept as design spec.
  * `tools/creative-testing.md`: ✅ banner; generator presets extended (1000/10000 V/A, 6 $R_{int}$ steps,
    no 400 Hz); load presets replaced with exact 11/10/11 arrays; §4 commands rewritten to actual
    raycast syntax (`/voltcraft generator <V> [A] [Hz]`, `/voltcraft load resistance|power|current <v>`).
  * `index.md`: status tags (✅/❌), exact counts, creative-testing entry added, `machinery/` + missing
    energy-bridge page gap noted.
* **Verification:** edits are wiki-markdown only; no build run (no code touched). Counts cross-checked via
  `grep`/`cat` of generated JSONs, enum sources, loot/worldgen providers, and `VoltcraftCreativeCommands`.

## [2026-12-23] fix | Air conduction, solar charging and passive switchgear

* **Wiring:** current needs a cable at every terminal. Removed the implicit links between neighbouring
  bare terminals and the joint formed by two devices facing the same empty block. End-to-end touching
  devices share a contact instead of a dead short (4709 A).
* **Switchgear:** busbar, junction box, knife switch and contactor are discovered as grid nodes.
* **Solar:** panels have a short-circuit limit and a blocking diode, shade panels below them, and count
  for an MPPT only when in a closed circuit with its input. MPPT current regulation no longer pulses;
  24 V bank low limit 17 V to 14.8 V so an empty LTO pack can charge.
* **Balance:** panel ratings follow 1 m² per block (mono 400 W to 215 W, poly 300 to 170, thin-film 250 to 150,
  CPV 700 to 380); voltages unchanged.
* **State:** block entity edits (fuel, cranking, cells) reach the kernel; charge and fuel mark the chunk
  dirty; cable temperatures survive island rebuilds; AC/DC follows the active sources every tick.
* **Battery rack:** charge is taken from and written back to the cells; one chemistry per rack.
* **Verification:** unit tests and 56 GameTests pass. Client screens not checked by eye.

## [2026-12-24] port | NeoForge 1.21.1, code review and roadmap audit

* **Platform:** Fabric 1.21.11 (Yarn) to NeoForge 21.1 for Minecraft 1.21.1 (Mojang names). One `main` source
  set, generators in `datagen/`, ores through a biome modifier, FE through the NeoForge energy capability.
* **Solver:** a panel's current-source line extrapolated to kilovolts at a cold start; with a controller's idle
  draw attached the solve never converged and meters froze at old readings. A controller asking 50 to 60 W
  of a 156 W panel could also cycle around its undervoltage floor for good. Failed solves are now retried
  from the open-circuit point, then from zero, and a diverged result no longer seeds the next tick.
* **Recipes:** 40 smelting and silver recipes were saved under `minecraft:` by the 1.21.1 helpers; ids are explicit now.
* **Fixed on the way:** creative generator current limit takes effect; transformers need AC and DC converters
  need DC; lava bucket is returned by the portable generator; `/voltcraft` commands need operator rights;
  Energy Bridge buffer is saved; a broken rack drops cells with their current charge.
* **Roadmap:** `implementation-plan.md` corrected where it disagreed with the code, with open problems listed
  (no time scale, tools before consumers, no performance budget).

## [2026-12-24] physics | Batteries, charging, sunlight and cable heat checked against real figures
* Cause of current into a full battery: the MPPT charged every chemistry to the lead-acid 14.4 V per 12 V and nothing stopped charge at 100%.
* Added resting/charging voltage split, coulombic losses, health-limited capacity, AC handling, storage time scale 72.
* Corrected: solar constant, panel temperature and low-light voltage, concentrator 320 W, silver and gold ampacity, rectifier efficiency, linear regulator 5 A, venting temperatures of water-based cells.
* Roadmap reordered: multimeter, cable merging, then consumers.

## [2026-12-24] physics | Waveform of inverters takes effect
* AC networks carry distortion and crest factor; rectifier bus follows the peak, transformers lose more on distorted supply.
* Fixed: a rectifier fed with DC multiplied the voltage by 1.41. Modified sine THD 28% to 29%, the least a three-level wave can have.

## [2026-12-24] roadmap | Plan rewritten around the real job of every component
* Rule: a component that seems pointless shows a missing effect in the simulation; add the effect, do not delete the component.
* New phases with acceptance criteria: consumers and energy balance, cells in time and cold, AC grid and motor, power quality, weather.
* Nichrome cable now heats: burns on touch, thaws snow and ice. Buck-boost limited to 40 A, so buck and boost keep their use.

## [2026-12-24] roadmap | Consumer figures taken from real devices
* Furnace 3000 W and 0.6 kWh per item (about 1 kg of iron), LED 9 W, generator 18% efficient on 27.9 MJ/kg coal, motor 4.3 A running and 26 A starting, ripple limit 1%.
* Replaces the earlier proposal of a 1000 W furnace with one item in 5 s.

## [2026-12-24] audit | Wires, AC phase and availability of parts
* Silver was unobtainable in survival, which blocked 21 items; galena now drops it. Rubber can be made from dandelions.
* Line resistance counted N-1 of N blocks and a single cable had none; device leads now add the missing half blocks.
* New `WireAccuracyTest` and `SurvivalObtainabilityTest`. Plan lists the parts of every planned device.

## [2026-12-24] feature | Insulated cables with two bare ends; three-phase planned
* Insulated cables conduct through two ends only and bend round corners when laid; plus and minus can lie side by side.
* Plan gains Phase 11b, three-phase supply. A test shows the kernel already solves three phases with a shared neutral.

## [2026-12-24] update | Foundations before the multimeter (Phases 6.8 and 8)
* Merged straight cable runs in the solver: 400 cables with 10 devices went from about 13 ms to 0.15 ms per tick.
* Added `GridManager.readingAt`, per-source frequency and phase, biome air temperature, cable wear and cell check time in saves, factory charge of new batteries.
* A mined battery block now keeps its charge; before, mining and placing it refilled it.
* Updated [[implementation-plan|the plan]] and `docs/kernel.md`.

## [2026-12-24] update | Frequency relays, daily temperature, cable fields, texture list
* AC sources of different frequency in one circuit now disconnect; air temperature follows height, hour and cover, and loose cells follow the air.
* The solver eliminates every cable node, so solid fields of cable are fast too; the matrix solve skips zeros.
* Added `docs/assets.md`, the brief for redrawing the textures; switches, breaker, fuse and generator now show their state. Concentrator panel name corrected to 320 W.

## [2026-12-24] update | Multimeter (Phase 7)
* Added `voltcraft:multimeter` with a replaceable battery bay, `CircuitProbe` and `DeviceFault`; updated [[tools/instruments-and-safety|Tools and safety]], [[implementation-plan|the plan]] and `docs/assets.md`.
* Removed the unused `BatteryBayData` and `BatteryCellSpec`: their linear voltages disagreed with the battery simulation and they lost the temperature of a cell.

## [2026-12-24] update | Consumers move to separate mods
* The user decided that VoltCraft is the electricity mod and consumers are separate mods on its API. Phase 9 is now that API.
* Lamps, furnace, motor, clock, sensor and controller moved with their figures, recipes and textures to [[ideas/consumer-mod|the idea page]].

## [2026-12-24] update | Cell charger, AAA cells, multimeter on two AA
* Added `voltcraft:battery_charger` (5–12 V DC, 4 bays) and AAA alkaline and NiMH cells; AA is now part of the names.
* The multimeter runs on two AA cells and draws 9.1 mW, a figure measured on a real meter.
* Fixed the battery rack: its average cell temperature was always 20 °C.
* Updated [[storage/battery-items|Battery items]], [[tools/instruments-and-safety|Tools and safety]], [[implementation-plan|the plan]], `AGENTS.md` and `docs/assets.md`.
* Fixed the frequency relay: any block placed or broken in the world restarted its countdown, so it could never trip while someone was building.
* The rack shows its charge as of now; it lagged by up to a second, 2% at the storage time scale.
* Merged the textures redrawn by Astra.

## [2026-12-24] update | Smaller terminals in the texture brief
* Terminals become 4x4 screw posts told apart by insulator colour, without frames or letters. `docs/assets.md` lists the 96 faces to redraw; sample in `docs/terminals.png`.

## [2026-12-24] update | Phase 9: public API 1.0.0
* New source set and jar `voltcraft-api`: devices, sources, readings, battery bays, built-in batteries. Guide in `docs/api.md`, example mod in `src/example`.
* Solver contracts moved from `api.*` to `simulation/core`; `KernelAttachedBlock` to `simulation/grid`; unused `Phasor` removed.
* Holding a cable or the multimeter shows the terminals of the block under the crosshair.
* One coal runs the portable generator for 39 s (1.4 kWh at 18%).
* In-game tests no longer rebuild every circuit in the middle of a tick, which made neighbouring tests read zero now and then.
* The README is rewritten and the repository renamed to VoltCraft.

## [2026-12-24] update | Phase 10: cells in time and cold
* Self-discharge by chemistry, for loose cells, tools, packs of other mods, racks and battery blocks.
* Lowest charging and working temperatures by chemistry; new faults `TOO_COLD` and `FROZEN` in the API (1.1).

## [2026-12-24] update | Phase 11: a real AC grid
* Sources synchronise when they start on a live line and trip when lines out of step are joined.
* Grid-tie and hybrid inverters do what their names say. Starting current in the API. Real trip curves for breaker and fuse.

## [2026-12-24] update | Phase 11b: three-phase supply
* Three-phase generator and rectifier, three-phase ports in the API, phase order and missing lines.
* Fixed: several terminals of one device on the same side were counted as separate wires.

## [2026-12-24] update | Phase 12: power quality
* Ripple on DC networks, capacitor bank, clean output of the linear regulator, ripple in the API and on the multimeter.
* Fixed: a stiff DC source could leave the solver jumping between "blocked" and "current limit", which froze every reading of the circuit.

## [2026-12-24] update | Phase 12b: house wiring
* Insulated cables became thin coloured wires on walls; mains cable, junction box, wall switch, sockets, distribution panel, plugs and extension leads. Page: conductors/house-wiring.
* API: `InputSpec.plug()`.

## [2026-12-24] update | Terminals and built-in sockets
* Input pair at the back, output pair at the front, AC pair of an inverter at the side; wires are drawn to the screw of their colour.
* Sockets in the front of inverters (1 to 3, none on grid-tie), the portable generator (2) and the three-phase generator (3, one per line).

## [2026-12-24] update | Short circuits
* A whole cable across two screws shorts them. Generators and lithium packs cut off, electronic converters retry, transformers and diode bridges burn out without a breaker.
* Fixed: a source alone on a network with fewer nodes than terminals crashed the server.

## [2026-12-24] decision | Corrosion dropped
* Phase 13 is gone; bare live conductors in water moved to phase 14, next to gloves and shock protection.

## [2026-12-24] update | Shock protection
* First part of phase 14: shocks count from the earthed side of the source, live wires in water, gloves, residual-current breaker. Thin wires stay in water.
* Fixed: a piece of a circuit behind an open breaker could still give a shock.

## [2026-12-24] update | Earthing
* Ground rod (at least 3 blocks deep, resistance from depth and soil), yellow-green wire, working earth core in mains cables, sockets and cords. Wet devices put voltage on their case; earth makes them safe and trips the residual-current breaker.

## [2026-12-24] update | Instruments and tools
* Second part of phase 14: clamp meter, oscilloscope, thermal camera, wire pliers, fuse cartridges 10-64 A, battery bench. The fuse box is now built empty.

## [2026-12-24] update | Earth is part of the circuit
* Earth wires, earth cores, rods and leaks are conductors in the solver. Live on earth trips an ordinary breaker, a leak draws power, a supply without earth gives no shock from one wire. AC sources join neutral and case; DC is earthed by hand on the minus. The meter shows the voltage to earth.
* Cords: `InputSpec.cordAt` sets the power inlet; the cord lies on the floor, is thinner and has a connector (API 1.2.0).

## [2026-12-24] feature | Engines started by hand, sounds
- Fuel generators start with a random number of pulls and are stopped by hand; a still engine burns no fuel.
- 27 sound events with vanilla stand-ins until own files exist; the list of files is in `docs/assets.md`, section 3.8.

## [2026-12-24] feature | Plug types
- `PlugType` in API 1.3.0: flat, common, red 16 A and red 32 A, each with its own cord and socket; two wall sockets for three phases.

## [2026-12-24] update | Wires are led by hand: click a terminal, lead the wire, click the other terminal; no more joining by itself

## [2026-12-24] update | Wires lie where they are clicked, straight off the screws; no lanes by colour, no filling of gaps, no sneaking

## [2026-12-24] update | Colour of a wire is only for looks; single wires branch
- Every end stores its screw, clamp or neighbour. Colours and sizes mix along a wire; a terminal takes several wires.
- Measured: a 170 W load at 230 V takes 180 W from a LiFePO4 block, so 30% of its charge lasts 6.7 minutes of play (8 hours of game time).

## [2026-12-24] update | Storage and fuel run 24 times faster than the clock instead of 72
- A full LiFePO4 block feeds 170 W for about 67 minutes of play; one coal lasts 116 s at full load. Watts, currents and the ratio of panels to loads stay the same.

## [2026-12-24] update | Instruments need their cells in creative mode too; release 0.7

## [2026-12-24] update | Devices of other mods report their temperature (API 1.4.0); oscilloscope and multimeter show it, the thermal camera also sees solar panels

## [2026-12-24] docs | Player guide on GitHub Pages

`site/` holds the player guide (https://ostapyrih.github.io/VoltCraft/): pages in `site/pages`, built by `site/build.py`, published by `.github/workflows/pages.yml`. Names, pictures and recipes come from the generated data; terminal layouts are the `DEVICES` table in `build.py` and must follow `getTerminalPositions`. This wiki stays the design knowledge base.

## [2026-12-24] feature | Mains charger for battery blocks (0.8)

`battery_charger_mains`: 230 V plug at the back, plus and minus at the front, 1500 W, 50 A, up to 60 V, 92 %. Constant current, constant voltage, float. Pack type and charge come from `StorageBank`, the number of packs in series from the voltage found. See [[storage/battery-blocks|Battery blocks]].

## [2026-12-24] feature | Mains cords are crafted items (0.8, API 1.5.0)

Four cords replace the automatic ones. The cord used decides thickness, earth and which sockets fit. `InputSpec.plug(type, others...)` lets a device ask for certain cords. See [[conductors/house-wiring|House wiring]].

## [2026-12-30] docs | Requests from mods built on VoltCraft collected, not scheduled: see [[ideas/requests-from-other-mods|Requests from other mods]]

## [2026-12-30] feature | Requests from other mods (0.9, API 1.6.0)

Common `c:` tags for seven metals, also used by our recipes. `ElectricalGrid.switchState`, `energyMeter`, `energyBridge`; `ProtectionEvent` once per trip and reset. New block `energy_meter`. The energy bridge loses 5 % for real and counts FE pulled out of it. See [[ideas/requests-from-other-mods|Requests from other mods]], [[conductors/house-wiring|House wiring]].

## [2026-12-30] feature | Energy bridge from FE to 230 V, new FE rate (0.9)

1 FE per tick is now 100 W instead of 25: one coal gives about 40,000 FE, close to other mods. New block `converter_fe`, 3 kW. See [[conversion/power-converters|Power converters]], sections 4.3 and 4.4.

## [2026-12-31] feature | Wires on stairs and through walls (0.10)

Wires lie on stairs, slabs and other uneven blocks. One click climbs one step. An outline shows the next piece. New block `wall_gland` takes all cores through a wall of up to 4 blocks. See [[conductors/house-wiring|House wiring]].

## [2026-12-31] docs | Player guide checked against the code, now also in Ukrainian

Terminals were read from every block in a game test and match the `DEVICES` table. Added: input limits of the DC converters, fuse sizes, cold limits of every battery, switches that join all single wires, more in-game messages. Ukrainian pages are in `site/pages/uk`, their names and labels in `site/uk.json`. `site/build.py` stops with an error when the two languages differ in headings, tables, links or circuits, so change both together.

## [2026-12-31] decision | Three branches of development: household, industrial grid, small electronics

Phases 15 to 23 in the [[implementation-plan|plan]]. Loads stay in separate mods (rule 5); household loads are listed in [[ideas/consumer-mod|consumer mod]]. A trial calculation settled at up to 35 kV; what stands in the way of transmission is the one-way transformer that lags a tick, lines cut by unloaded chunks, fixed frequencies and the dense matrix. They are Phase 17 and come before any block of the grid branch.

## [2026-12-31] decision | Industrial generators and their drives are separate blocks

One synchronous generator, five sources: steam, water, wind, sun, engine. Household sources stay single blocks and get a phase of their own, 16b (proposed). See the [[implementation-plan|plan]].

## [2026-12-31] decision | Devices get shapes of their own, small loads listed

36 device blocks are plain cubes; Phase 14b of the [[implementation-plan|plan]] gives them the size and outline of the real device in four packs, sources first. Household sources of Phase 16b agreed. Small 5–24 V loads are listed in Phase 15.

## [2026-12-31] decision | Portable power gets a phase of its own

Phase 15b of the [[implementation-plan|plan]]: power banks, three power stations and folding solar panels, asked for by the user.

## [2026-12-31] lint | The whole plan checked for order, balance and figures

Changed in the [[implementation-plan|plan]]: steam from 28% to 18–22%, hydro needs 50 source blocks, first stations moved to Phase 18, 500 kW at 10 kV, heavier 400 V cable, one-phase transfer switch in Phase 16b, no separate UPS.

## [2026-12-31] decision | No new fuels for now

The engine drive and biofuel leave the [[implementation-plan|plan]]. Sources burn what a furnace burns.

## [2026-12-31] decision | Small phone panel, a real cell charger, a model for everything

In the [[implementation-plan|plan]]: the folding panel is 20 W for phones, not 110–220 W. Phase 14b now covers real size and connection as well as shape; the cell charger becomes a small tray with a 230 V cord.

## [2026-12-31] decision | Folding panels of 25, 50 and 100 W

The two larger ones also charge a power station. Work on Phase 14b of the [[implementation-plan|plan]] started with the cell charger and the generators.

## [2026-12-31] decision | Small things first, in portions

The [[implementation-plan|plan]] is cut into portions from the foundation up: USB adapter, cable and cell charger; other low voltages; small loads; pocket power; stations; then the new look of older devices. The cell charger runs on USB 5 V, not on a mains cord.

## [2026-12-31] feature | USB adapter, USB cable, cell charger as a tray (API 1.7.0)

Portion 1 of the [[implementation-plan|plan]]. The adapter sits in an outlet and is a device of the grid with nodes of its own; `PlugType.USB` is the first DC plug. The charger lost its screws, runs on 5 V, shares 2 A and shows its cells and lamps. Found on the way: two adapters side by side shared nodes and shorted the mains; each now has four of its own.

## [2026-12-31] decision | Small loads are out of scope

The [[implementation-plan|plan]] keeps them only as an idea for another mod, at its end; portions renumbered.

## [2026-12-31] feature | Low voltage: 12 V, 24 V, USB-C, USB sockets, thin cable

Portion 2 of the [[implementation-plan|plan]]: three more adapters and cords, `socket_usb`, `socket_usb_dc`, `dc_terminal`, `cable_low_voltage`; `PlugType.USB_C`, `DC_12`, `DC_24` in API 1.7.0. Found on the way: both cores of the new cable shared a grid node and shorted it (`WireNodes.run`).

## [2026-12-31] feature | Folding panels, power banks, power stations

Portions 3 and 4 of the [[implementation-plan|plan]]. New plug type `SOLAR`; a block may hold several ports (`SupplyPart`); USB devices take less when their supply sags. One USB cable carries about 12 W, so a phone needs 3 to 4 minutes, not 2.

## [2026-12-31] feature | Sources with a shape of their own, panels that lean

Portion 5 of the [[implementation-plan|plan]], pack 1 of the new look: portable and three-phase generator, hand dynamo, four solar panels. Terminals did not move.

## [2026-12-31] feature | Shade between solar panels

Panels, walls and trees to the east and west now take the direct sun from a panel (`PanelShade`), see [[generation/solar-panels|solar panels]].

## [2026-12-31] release | 0.11: low voltage, portable power, sources with a shape of their own

Textures of 47 files by the artist. API 1.7.0.

## [2026-12-31] feature | Sockets and adapters with a real shape

Asked for by the user after 0.11: a flat picture on a plate and a square bar looked poor. Positions of the wires did not move.

## [2026-12-31] feature | Round wires and cords, 12 and 24 V adapters as bricks

Asked for by the user: adapters that are not USB look different in life, and the cables still looked poor. Only the look changed; positions, outlines and figures did not.

## [2026-12-31] fix | Plugs keep one size

The user saw them swell from socket to socket like parachutes. Plugs and adapters now have fixed sizes after real ones, and the wells and collars of wall sockets were made smaller to match.

## [2026-12-31] feat | Batteries, rack and bench with a real shape

Pack 2 of Phase 14b: lead-acid case, metal modules with charge lamps, nickel cells in a tray, a rack that is a dense 4 × 4 pack of visible cells with nickel strips, a table for the bench. Terminals stay where they were. New textures are temporary (`docs/assets.md`, 3.20).

## [2026-12-31] feat | Converters and switchgear with a real shape

Packs 3 and 4 of Phase 14b: 25 more blocks are no cubes. Outlines in `DeviceOutlines`, models in `DeviceModels`. The fan of an inverter turns while it runs. Terminals stay where they were. New textures are temporary (`docs/assets.md`, 3.21).

## [2027-01-01] docs | README and player guide for 0.12

All pictures were taken again with the present shapes; the guide has seven more, in both languages. README, the index of this wiki and the roadmap follow the code again.

## [2027-01-01] feat | Phase 16: a house that protects itself

Modular panels with 15 modules, voltage relay, selective breakers, two-way and crossover switches, dimmer, timer switch, metering and outdoor sockets, shock from a loose end, leaks from fixtures in water. Found by the new tests: the relay opened after every rebuild of the network, a short overloaded the thermal part of a breaker within one tick, and water washed fixtures off the wall. Textures of the modules are temporary (`docs/assets.md`, 3.22).

## [2027-01-01] fix | Solar flicker, battery strings, poles and the USB charger

Reported by the user after playing. The controller no longer goes out and on at sunrise; a full pack in a string lets a balancing current past; panels have their plus in front, where the picture shows it; batteries have plus at the left of whoever places them; the cell charger has its USB port on top; a cord pulled out of a folding panel is gone on the clients too (an empty update tag was thrown away by them). Wires on panels placed before must be swapped.

## [2027-01-01] fix | The cell charger shares power, batteries side by side checked

The bays shared 2 A whatever the cell, so four AA NiMH drew 3 W of the 10 W there are. Now they share the watts. A cell put in at 99.9% was neither charged nor shown as full; it is full now, in the bench too. Three batteries side by side, fed at one end: the nearest gets up to three times the current at first, they even out to within a few percent and all fill (`BatteryStringTest`).

## [2027-01-01] fix | Batteries charge to 100% again

Reported by the user. Two causes, both measured with all five kinds: a bank that had been full once was not charged again above 95%, so after a night it stayed at 97–98.5%; and the loss in the wires kept the voltage at the battery below its full one, so the last percent went slowly or not at all beside a load. The controller and the mains charger now start a new cycle below 99% and every morning, and read the voltage at the packs (`BankView`), as real ones do with sense wires.

## [2027-01-01] release | 0.12.1

Modular panel, voltage relay, two-way and crossover switches, dimmer, timer switch and outdoor sockets, with the textures of the artist, and the fixes of charging, polarity and cords found in play.

## [2027-01-01] feat | Five converters instead of ten

Asked by the user, who found their roles crooked. One transformer with both windings in the matrix instead of two that passed power on a tick later; one DC converter instead of buck, boost and buck-boost; the linear regulator is a part; no square wave inverter, and the modified sine one is the cheap 1500 W one with the simple recipe (it had cost more than the pure sine). The hybrid charges its battery from what the grid has left over. The window of the transformer showed the DC input mode of an inverter; only the caption was wrong. It shows the side that feeds and the real screw sides now. Removed blocks are gone from worlds.

## [2027-01-01] feat | Adapters for 9 to 24 V on one DC cord

Asked by the user. Six adapters of 2 A (9, 12, 16, 18, 21, 24 V) and one round cord for 3 A in place of two cords that did not fit each other. The voltage is printed on the adapter, a wrong one is announced. Cost rises evenly, one capacitor per step. The round port of the power stations gives 3 A instead of 5. API 1.8.0: `PlugType.DC` replaces `DC_12` and `DC_24`, which are gone since no other mod uses them.

## [2027-01-01] feat | Wires named by size, useless ones gone

Asked by the user, to whom only the 2.5 mm² wire made sense. Copper wires of 2.5, 16 and 50 mm² for 32, 100 and 200 A; the 16 mm² one had been rated 120 A and only burnt at about 245. Every wire says its amps, watts and purpose in the tooltip. Bare copper and gold are parts now. Silver wire, the superconductor and the aluminium line are gone; aluminium comes back with poles.

## [2027-01-01] feat | The modular panel says which cable a breaker guards

Asked by the user, who could not tell. Groups 1, 2 and 3 carry their number and an arrow to the side of their cable, and the label under the crosshair names it too. The guide says that two modules in one group are in series, not two lines; for more than three lines a second panel is fed from a group. Pictures show one breaker per line.

## [2027-01-01] fix | Inverters find the voltage of their battery

Reported by the user: a television in standby (8 W) on a 1.5 kW inverter with a 12 V battery, and the window showed 2 W. The inverter was still set to 48 V, so it was off and 2 W was its own idle draw. It now takes the voltage that lies steadily on its input for a second; the grid-tie one keeps its buttons, because solar panels have no fixed voltage. The window says when the battery is missing or too low.
