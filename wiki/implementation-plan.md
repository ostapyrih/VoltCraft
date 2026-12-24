# VoltCraft Implementation Plan & Roadmap

This page is the single source of truth for project status. Other pages (`core-idea.md`, category pages, `Readme.md`) link here instead of restating phase status. Dated history lives in [[log|Activity Log]].

## Roadmap at a glance

| Phase | Scope | Status |
| --- | --- | --- |
| 1–4 | Materials & ores, cables, storage, electrical core (no separate write-up; see `wiki/log.md` and git history) | ✅ Done |
| Grid-rehaul | Kernel-island simulation core replacing `ElectricalGrid` (details below) | ✅ Done |
| 5 | Power conversion & inversion | ✅ Done |
| 6 | Photovoltaics, MPPT, realistic circuit dynamics, Energy Bridge | ✅ Done |
| 6.5 | Core stabilisation: real overcurrent protection, CI GameTests, docs aligned with code | ✅ Done |
| 6.6 | Port to NeoForge 1.21.1 | ✅ Done |
| 7 | Consumers (machinery): first loads a survival player can power | ⏭ Next |
| 8 | Diagnostic instruments, modular tools, bench & PPE (formerly Phase 7) | Queued |
| — | Deferred ideas: insulation fire (`Blocks.FIRE`), flow batteries, graphite blocks | Not committed |

### Phase 6.5: Core Stabilisation (DONE)
* **Switchgear protection (decided 2026-12-08):** only the circuit breaker and the fuse box carry a `KernelAttachedBlock` block entity and measure current.
  * ✅ `CircuitBreakerBlock` / `FuseBoxBlock` create their block entities; a trip/blow in the BE flips the blockstate (`showTrip()` / `showBlow()`).
  * ✅ `BreakerElement` has a thermal-magnetic trip curve: rated 32 A, instant at 10×, thermal ~3.3 s at 2×. Ratings in `wiki/conductors/switchgear.md`.
  * ✅ `FuseElement` keeps its integrity model (30 A rated, ~11 s at 60 A); a blown fuse is replaced with `fuse_alloy_ingot`.
  * ✅ Knife switch, contactor relay, copper busbar and junction box stay passive grid nodes (node seeding, no BE). Their unused block entities, element classes and `BlockEntityType` registrations are removed.
  * ✅ Player-built GameTests (`GridRegressionGameTests`, `SolarChargingGameTests`): every cable of a charging circuit is required, passive switchgear conducts, no energy from nowhere.
  * ✅ GameTests (`SwitchgearProtectionGameTests`): a short circuit trips the breaker, a 2× overload trips it thermally, a short blows the fuse, nominal current trips neither.
* ✅ **CI runs GameTests:** `gametest` job in `.github/workflows/build.yml`. The six previously red GameTests were fixed at the root, none skipped:
  * the MPPT counted only a panel touching its input (island looked up by block position, never a node key);
  * the generator rig's LOAD3 terminal sat on the "pure-cable" rail node the cut tests break;
  * after the battery left, Newton cycled around the converter input's constant-power kink at 1 V, with the solar node collapsed near 0 V, and every later tick restarted from that failed iterate. A converter input now falls back to a resistor below its UVLO voltage (`0.9 × minVin`) instead of 1 V, and a failed solve retries once with constant-power loads stamped as plain current draws, which only settles on the stable high-voltage operating point.
* **Docs aligned with code:** `AGENTS.md` laws, root `core-idea.md` (pointer to `wiki/core-idea.md`), `switchgear.md`, `KernelAttachedBlock` javadoc, relative wiki links.

### Phase 6.6: Port to NeoForge 1.21.1 (DONE)
* Moved from Fabric 1.21.11 (Yarn) to NeoForge 21.1 with Mojang names; one `main` source set, generators in `datagen/`.
* Energy Bridge exports FE through the NeoForge energy capability instead of TeamReborn Energy.
* Ores are added by a data-driven biome modifier (`overworld_ores`).
* Fixed on the way: creative generator current limit now limits, converters reject the wrong waveform
  (a transformer gives nothing on DC), lava buckets come back empty from the generator, `/voltcraft`
  commands need operator rights.
* Worlds do not carry over: 1.21.11 saves cannot be opened in 1.21.1.

### Open problems of this plan (need a decision)
* **No time scale.** Batteries charge in real seconds. One 215 W panel yields about 36 Wh per Minecraft day
  (10 minutes of sun), a LiFePO₄ block holds 4800 Wh: over 130 days for one charge. Pick a scale before
  Phase 7, since every consumer rating depends on it.
* **Phase 8 does not depend on Phase 7.** A multimeter only needs voltage and current that already exist,
  and it is what a player lacks when a circuit does not work. Suggested order: multimeter first, then consumers.
* **No performance budget.** The solver is dense, so cost grows with the cube of the node count and every
  cable is a node. Merging straight cable runs into one branch should come before large bases.
* **Float charging does not hold.** The controller re-enters Bulk as soon as the rail is under 14.3 V per 12 V,
  and Float is 13.6 V, so a full battery is topped up at absorption voltage over and over.
* **Not done although listed under Phases 5 and 6:** see the corrections in those sections.

### Phase 7: Consumers / Machinery (NEXT)
* First real loads so a survival grid has something to power besides the Energy Bridge: lamp (resistive), electric furnace (resistive heater), motor (later, inductive on AC).
* Each consumer uses `ElectricalState` (brownout slows/halts, surge damages) and gets a `wiki/machinery/` page.
* Scope and exact ratings to be agreed before implementation.

### Grid-rehaul: kernel-island simulation core (DONE, replaces the old DC/MNA description)

* ✅ Single solve point `simulation/grid/ElectricalKernel.java` — Newton solve over complex `Y·V = I`, returns `KernelSolveResult` (`voltage`, `converged`, `singular`, `residual`, `newtonIterations`, `linearEliminationSteps`, `fallbackActive`); one `tick()` = one solve + RK2 at `DT = 0.05 s`, gated on `converged && !singular`. Frozen constants in `api/electrical/GridConstants.java` (`NEWTON_MAX_ITER = 40`, `NEWTON_TOL = 1e-6`, `NEWTON_MAX_STEP = 50.0 V`, `NEWTON_RESIDUAL_FLOOR = 1e-10`, `LINEAR_RESIDUAL_TOL = 1e-9`, `AMBIENT_C = 20.0 °C`, `AC 50 Hz`).
* ✅ `GridManager` builds deterministic electrical islands (union-find over cable adjacency + same-block terminal ownership, `POS_ORDER` ordering), holds per-island kernels/voltages/omega, handles transitions via position-matched warm-start carryover (sourced islands only — sourceless islands keep the loads-open bias so removal/fuel-exhaustion goes dark). The old voltage-snapshot logic and island rebuild path were removed; persistence is cables-only (`PERSISTENCE_KEY = "voltcraft_power_grids"`).
* ✅ Phasor math in the complex domain: `api/electrical/Complex.java`, `api/data/Phasor.java`, `api/electrical/Conductor.java`. Per-island `omega`: `0` for DC, `2π·50` with an active AC source. New files `IslandContext.java` (island snapshot contract), `ElectricalTickDedupe.java` (exactly-once discrete phase per tick), `CableConductorAdapter.java` (cable `0.001 Ω` default).
* ✅ `BatteryElement` — Thevenin equivalent (`V_term = V_emf(SoC) − I·R_pack`, `[SoC, T, health]` state, open-BMS `1 MΩ`, `60 °C` open / `55 °C` reclose, `1e-4 Ω` pack-R floor). `ConverterElement` — 4-terminal (staged demand in / staged EMF out, `0.05 Ω`, UVLO/thermal/overvoltage latches, AC-island resistive approximation `R = Vnom²/P`).
* ✅ MPPT — real P&O tracker (`MPPTLogic`) with Bulk/Absorption/Float and output-current foldback (`P_out,max = P_solar·η`, `I_max = min(60 A, P_out,max/V_bus)`); unpowered outputs stamp open (0 A at 0 W, no phantom current).
* ✅ Energy Bridge `converter_eu` — 230 V AC (`207–253 V`, `f ≥ 40 Hz`) → FE (`25 W → 1 FE/t`, `10 kFE` buffer, `512 FE/t` max push, thermal + surge latches) via `EuConverterLogic`.
* ❌ Deleted and must not be referenced as current: `ElectricalGrid`, `GridNode`, `GridConductor`, `GridTopologyHelper`, `ModifiedNodalAnalysis`, `ACSolver`, `api/energy/*` (empty legacy dir), old `api/grid` legacy types. Full kernel contract: `docs/kernel.md`.

### Phase 5: Power Conversion & Inversion (COMPLETED)
* Implemented DC-DC converters, AC transformers, AC-DC rectifiers, and DC-AC inverters with isolated multi-port bridge entity architecture, 32-bit packed word telemetry, and interactive industrial tuning GUI.
* **Storage & Conversion Updates Completed:**
  * **Thermodynamic EMF Charging Threshold:** Batteries strictly reject charging current when applied terminal voltage $V_{\text{terminal}} \le V_{\text{emf}}$ ($\Delta\text{SoC} = 0$).
  * **Overvoltage Thermal Runaway Hazard:** High overvoltage ($V_{\text{terminal}} > 1.05 \times V_{\text{max}}$) triggers destructive Joule heating ($V_{\text{excess}} \cdot I$) driving cells into thermal runaway and detonating the block. ❌ Not in the kernel: battery blocks open their BMS at 60 °C and never explode; only loose cells do.
  * **Cell Temperature Tracking & Cooling:** Added dynamic cell temperature modeling with ambient passive convective cooling down to 20°C and live temperature telemetry in chat and HUD.
  * **Inverter DC Input Modes:** Added switchable nominal input voltage modes (12V, 24V, 48V) with dynamic under-voltage lockout (UVLO: 10V, 20V, 40V) and overvoltage protection (OVP: 16.5V, 33V, 66V).
  * **Interactive GUI Presets & Telemetry:**
    * DC-DC Converters: Restricted to discrete industrial standard presets `[5V]`, `[12V]`, `[24V]`, and `[48V]` with active indicator (e.g. `► 12V ◄`) and removed arbitrary free-tuning controls.
    * Inverters: Dedicated `[12V In]`, `[24V In]`, and `[48V In]` configuration buttons with active input voltage display and dynamic UVLO/OVP limits.
    * Fixed client/server initialization race condition in `ConverterScreenHandler` and `ConverterScreen` by pre-populating client property delegate from block entity and making control rebuilding reactive across ticks.
    * Direct C2S network packets (`SetConverterVoltagePayload` and `SetConverterInputVoltagePayload`) for instant zero-latency UI synchronization.
    * Signed 32-bit packed telemetry across network delegates to eliminate 16-bit negative overflow on power > 3276.7W.
    * Expanded GUI width to 300px HUD with dedicated 3-column input, system, and output panels.
    * Dedicated GUIs and screen handlers for Creative Load and Creative Generator.
    * Registered all Phase 6 Solar PV blocks and generator blocks into the `VoltCraft Power Grid` creative item group tab.

### Phase 6: Photovoltaics, MPPT & Realistic Circuit Dynamics (COMPLETED)
* **Real Circuit Physics & Instantaneous Response:**
  * Removed artificial slow demand slew ramping (`slewDemandUp` +10%/tick and cap growth delays). Inverters and converters respond instantaneously to connected loads as in real electronics.
  * **Battery Terminal Voltage Sag:** Ohm's law terminal drop ($V_{\text{terminal}} = V_{\text{ocv}} - I \cdot R_{\text{pack}}$) accurately models battery sag under high current discharge (e.g. 8000W inverter on high-internal-resistance packs).
  * **Brownout Foldback ("Use What It Has"):** Overloaded inverters and converters fold back output voltage ($V_{\text{out}} = P_{\text{available}} / I_{\text{out}}$) entering `ElectricalState.BROWNOUT`, delivering available power without tripping or cycling on/off.
  * **Debounced UVLO with Cooldown Latch (superseded: converters now brown out without latching, the inverter keeps a 200-tick low-battery and overload cooldown):** Replaced 20Hz rapid chatter with a 4-tick debounced trip and 60-tick (3s) latch cooldown with voltage hysteresis.
  * **MPPT Charge Controller & Battery Bus Realism:**
    * **Zero Phantom Power at 0W Solar:** (historical) `calculateAvailableOutputCurrent()` strictly returned `0.0A` when `availSolar == 0.0` or `inputVoltage <= 1.0`, completely eliminating phantom 60A output current when unpowered or at night.
    * **MNA Parallel Current Source Injection (historical — pre-rehaul, now superseded by the kernel islands above):** In the old `ElectricalGrid.java`, unpowered MPPT outputs were stamped as open circuits so they neither sink nor leak reverse current. During active charging with downstream storage, Bulk charge stage injected available solar current directly ($I = \frac{P_{\text{solar}} \times \eta}{V_{\text{bus}}}$). The battery bus voltage was determined strictly by battery $V_{\text{ocv}} + (I_{\text{solar}} - I_{\text{inverter}}) \cdot R_{\text{pack}}$, preventing artificial Thevenin EMF inflation. ✅ Shipped equivalent today: `ChargeControllerBlockEntity` ideal-diode OR-ing (`max(E_CV, V_bus)`), signed-forward CC, foldback-capped EMF, plus kernel open-port isolation (`requiresReturnPath`).
    * **Downstream Storage Detection & 3-Stage Charging:** When no battery is present, the MPPT acts as a regulated power supply matching the configured preset. When battery storage is present, it executes Bulk/Absorption/Float matched to the nominal bank.
    * **Battery Bank Presets & Mismatch Protection:** MPPT screen supports `[12V Bank]`, `[24V Bank]`, and `[48V Bank]` presets. Connecting an MPPT set to 12V to a 24V/48V battery bank trips protective shutdown to prevent cross-voltage destruction.
    * **MPPT GUI Controls:** Dedicated `MPPT Charger` dashboard with active bank selection (`► 24V Bank ◄`), nominal bank telemetry, and trip reset.
  * **Surge Recovery (historical, battery blocks no longer report SURGE):** Batteries and battery racks automatically recover from `ElectricalState.SURGE` to `ElectricalState.NOMINAL` when receiving controlled DC charging within safe voltage thresholds.
  * **Rotary Energy Bridge (230V AC to FE):**
    * Converts 25W continuous real AC power into 1 FE/t ($P / 25.0$ FE/t) through the NeoForge energy capability, usable by any FE consumer.
    * Strictly requires 230V AC ($207\,\text{V} \le V \le 253\,\text{V}$, $f \ge 40.0\,\text{Hz}$).
    * DC waveforms ($f < 40\,\text{Hz}$) and brownouts ($V < 207\,\text{V}$) produce 0 FE; overvoltage ($V > 253\,\text{V}$) trips protection.
    * Decoupled `EuConverterLogic` handles energy buffering (10,000 FE capacity, 512 FE/t max push), thermal dissipation, and fractional power accumulation.
    * Interactive client HUD (`EuConverterScreen`) displays real-time input telemetry, conversion efficiency, buffer state, and trip reset.


### Phase 8: Diagnostic Instruments, Modular Tools, Bench & PPE (QUEUED, formerly Phase 7)
* Needs only Phase 6.5; see the ordering note above.
* Multimeter, Oscilloscope tablet, Clamp meter, Thermal camera.
* Insulated gloves, Wire strippers.
* Battery charging bench and diagnostics suite.
