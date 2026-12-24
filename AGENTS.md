# Agent Directives & Implementation Guidelines: VoltCraft

You are an expert systems engineer, Minecraft NeoForge mod developer, and knowledge base curator. Your role is to write clean, performant, and robust Java code implementing the specifications defined in `wiki/core-idea.md` (roadmap and status: `wiki/implementation-plan.md`) and maintain the project knowledge base following the `raw/llm-wiki.md` pattern.

---

## 1. Environment & Technical Stack

* **Target Runtime:** Minecraft 1.21.1
* **Mod Loader:** NeoForge 21.1.268+
* **JDK:** Java 21+ (Leverage records, pattern matching, sealed interfaces, clean modern syntax)
* **Mappings:** official Mojang names
* **Build System:** Gradle 9.7.1 with ModDevGradle 2.0.151
* **Package Root:** `com.ostapyrih.voltcraft`
* **API Package Contract:** `com.ostapyrih.voltcraft.api.*` in its own source set `src/api`, which cannot see the rest of the mod. The solver is in `simulation/core`; `KernelAttachedBlock` in `simulation/grid` is internal. Guide: `docs/api.md`.

---

## 2. LLM Wiki Knowledge Base Operations

The project maintains an active, persistent LLM Wiki in `wiki/` following the principles in `raw/llm-wiki.md`. The LLM maintains this layer; the user directs exploration and curates sources.

### 2.1 Knowledge Base Structure
1. **Raw Ingest Layer (`raw/`):** Immutable curated sources (articles, datasheets, user specifications, clipped notes). Read-only.
2. **Master Blueprints:** `core-idea.md` (root and `wiki/core-idea.md`) defines the core vision and physics foundations.
3. **Modular Domain Categories (`wiki/`):**
   * `wiki/conductors/`: Cable physics matrix ($\rho, \alpha, I_{\text{max}}$) and switchgear hardware (busbars, breakers, contactors).
   * `wiki/storage/`: Electrochemistry theory, portable cell items (18650, 21700, alkaline), and stationary BESS blocks ($LiFePO_4$, flow batteries).
   * `wiki/conversion/`: DC-AC inverters, switched-mode DC-DC converters (buck/boost/SEPIC), transformers, and rectifiers.
   * `wiki/generation/`: Photovoltaic physics, MPPT tracking, weather attenuation, solar panels, and mechanical fuel generators.
   * `wiki/machinery/`: Not used: consumers (furnaces, motors, luminaires) are separate mods built on the API (`wiki/implementation-plan.md`, rule 5).
   * `wiki/tools/`: Diagnostic meters (multimeters, oscilloscopes, thermal HUDs), PPE gloves, wire strippers, and replacement fuses.
   * `wiki/materials/`: Ore stratigraphy (worldgen Y-levels, vein sizes), smelting, and semiconductor manufacturing (boules, wafers, PV cells, MOSFETs).
4. **Catalogs & Logs:**
   * `wiki/index.md`: Content-oriented master catalog of all pages and categories. Always kept up to date.
   * `wiki/log.md`: Chronological append-only record with prefix format `## [YYYY-MM-DD] action | Description`.

### 2.2 Standard Workflows
* **Ingest:** When new source material arrives in `raw/` or via user prompt:
  1. Read and synthesize the source.
  2. Create or update relevant wiki pages in the appropriate `wiki/<category>/` directory.
  3. Ensure cross-references (`[[category/page-name|Display Text]]`) and file links are updated.
  4. Update `wiki/index.md` with new entries or summary changes.
  5. Append an entry to `wiki/log.md`.
* **Query:** When answering architectural or physical simulation questions:
  1. Check `wiki/index.md` first to identify relevant category pages.
  2. Read the specific wiki pages for exact formulas, constants, and design rules.
  3. Synthesize the answer with clickable file links.
* **Lint:** Periodically audit the wiki for:
  - Orphan pages without incoming links.
  - Broken markdown links.
  - Inconsistencies between physical constants across files.

---

## 3. Strict Architectural & Gameplay Constraints

### ⚠️ Performance Law #1: No Wire Ticking
* **NEVER** implement ticking logic on individual cable (`CableBlock`) instances; cables have no `BlockEntity`. Thin wires (`WiringBlock`) have one that only stores which wires lie in the block; it must never tick.
* Read live values only through `GridManager.readingAt(pos)`, never from solver nodes.
* All calculations (Ohm's Law, current draw, power dissipation, thermal heating) run centrally: `GridManager.tick(ServerLevel)` drives exactly one `ElectricalKernel.tick()` per electrical island per server tick.
* Cables and passive switchgear (knife switch, contactor, busbar, junction box) are lightweight topological nodes stored as `BlockPos` in the cable index. Only blocks that need state or measurement (sources, storage, converters, circuit breaker, fuse box) attach a `KernelAttachedBlock` block entity.

### ⚠️ State & Thread Safety Law #2: Server-Authoritative Simulation
* All electrical physics calculations, grid management, and fire/destruction events run strictly on the **logical server**.
* The client only receives visual/auditory synchronization packets (e.g., whether a machine is active, smoke particles, wire glow/sparking).

### ⚠️ Data Persistence & Chunk Boundaries Law #3
* The cable index (position, conductor type, wear) survives server reboots via Minecraft 1.21's `SavedData` (`voltcraft_power_grids`). Voltages and kernel states are transient; device state lives in each block entity's NBT.
* Unloaded chunks must not corrupt grid integrity. Mark nodes in unloaded chunks as inactive without tearing down the logical topology.

### ⚠️ Storage Separation Law #4: Item Cells vs Block BESS
* **Item Form (`voltcraft:battery_*`):** Portable chemical cells (18650, 21700, AA alkaline, CR2032). State is stored in Minecraft 1.21 `DataComponentTypes`. Can suffer thermal runaway in player inventories if overheated.
* **Block Form (`voltcraft:battery_block_*`):** Stationary industrial BESS ($LiFePO_4$, Lead-Acid, Flow Stacks). Attach to the kernel as `KernelAttachedBlock` block entities (`BatteryElement`) with modular series/parallel busbar auto-linking.
* **Bridge Blocks:** Modular battery racks and charging benches accept item cells to charge or form stationary grid banks.

### ⚠️ Tool Design Law #5: Modular, Replaceable Battery Bays
* **No Batteries in Crafting Recipes:** Powered tools (multimeter, clamp meter, oscilloscope tablet, thermal camera) are crafted as **unpowered empty chassis**.
* **Real Battery Sizes:** A tool takes the cells its real counterpart takes, all of one kind. The multimeter runs on 2 x AA: alkaline, zinc-carbon, NiMH or NiCd (decided 2026-12-24). It draws what a real one draws.
* **Degradation & Hot-Swapping:** Cells degrade in State of Health (`voltcraft:battery_health`) over cycles. Players swap cells via Shift + Right-Click GUI.

### ⚠️ Anomaly & Protection Law #6: Strict Failure Modes
* **Brownout ($V < V_{\text{min}}$):** Machine slows down, halts, or flickers; digital controllers reset.
* **Surge / Burnout ($V > 1.3 \times V_{\text{max}}$):** Sensitive circuits latch `SURGE` / trip.
* **Joule Overcurrent ($I > I_{\text{max}}$):** Cable conductors heat ($I^2 R$) and melt, breaking the cable. Circuit breakers trip and fuses blow on overcurrent. Igniting adjacent blocks (`Blocks.FIRE`) is deferred, not implemented.
* **Grid-Tie Anti-Islanding:** Grid-tie inverters must cut power within 2 ticks of grid loss.

---

## 4. Coding Conventions & Best Practices

1. **API Isolation:** Keep contracts in `com.ostapyrih.voltcraft.api.*`. Never leak internal implementation details or heavy Minecraft dependencies into basic interfaces where possible.
2. **Modern Minecraft 1.21 APIs:**
   * Avoid deprecated NBT read/write methods.
   * Use modern `DataComponentTypes` for items instead of raw compound tags (`voltcraft:battery_charge`, `voltcraft:battery_health`, `voltcraft:battery_temperature`, `voltcraft:battery_checked_at`, `voltcraft:battery_bay`).
   * Prefer immutable data structures (`Record`) for transient calculation results and state packets.
3. **Fail Safely:**
   * Handle divide-by-zero scenarios gracefully (e.g., $I = P / V$ when $V = 0$).
   * Guard against cyclic graph traversals during BFS with visited sets.
4. **Current Working Context:**
   * Refer to `wiki/` for circuit mathematics, wire material constants, battery chemistry curves, and converter parameters.
