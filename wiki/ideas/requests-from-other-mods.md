# Idea: requests from other mods

**All six are done in 0.9 (API 1.6.0), 2026-12-30.** How to use them is in the [API guide](../../docs/api.md). Two things the
requests did not say: a tripped lever of a distribution panel reads as open, and the energy meter is for one phase.

What mods built on VoltCraft were missing. Checked by reading the code of
0.8.1 (API 1.5.0, commit `a6626ba`), not in the game. Everything is useful to any mod: VoltCraft knows nothing of money,
tariffs or subscribers.

## 1. Common tags for materials (needed)

The mod has no `c:` tag, so recipes of other mods do not accept its metals.

| Item tag | Item |
| --- | --- |
| `c:ingots/lead` | `voltcraft:lead_ingot` |
| `c:ingots/nickel` | `voltcraft:nickel_ingot` |
| `c:ingots/silver` | `voltcraft:silver_ingot` |
| `c:ingots/zinc` | `voltcraft:zinc_ingot` |
| `c:ingots/aluminum` | `voltcraft:aluminum_ingot` |
| `c:ingots/lithium` | `voltcraft:lithium_ingot` |
| `c:nuggets/silver` | `voltcraft:silver_nugget` |

* Generate them beside `VoltcraftBlockTagGenerator`, and add them to `c:ingots` and `c:nuggets`.
* Let VoltCraft's own recipes take the tag where the balance allows it.
* **Done when** a recipe of another mod with `c:ingots/lead` takes VoltCraft's lead without a data pack.

## 2. State of switchgear through the API (needed)

The contactor already follows redstone; that stays. But it has no block entity, so `ElectricalGrid.device` is empty for it,
and another mod has to read the `closed` property of a class outside the API.

* A reading in `ElectricalGrid`: closed, open or tripped, for contactor, knife switch, breaker, residual-current breaker and fuse box.
* Read only. No resetting of protection and no switching through the API.
* **Done when** a mod compiled against `voltcraft-api` alone tells an open contactor from a tripped breaker.

## 3. An event when protection trips (nice to have)

Breakers and fuses already report `DeviceFault.TRIPPED`, but only when asked, and a reading walks the whole circuit.

* A server event for a trip and for a reset: level, position, what happened. It informs and cannot be cancelled.
* **Done when** a listener gets exactly one event for one trip.

## 4. Energy bridge (nice to have)

Volts, amps, watts and the fault are already in `ElectricalGrid.device`, the stored FE in NeoForge's energy capability.

* Add the FE given per tick and the most it can give. State the 95% efficiency and the limit in `docs/api.md`.

## 5. Household energy meter (idea)

There is no block that counts kWh, though every house has one and the plan says VoltCraft measures electricity.
It would sit between the supply and the distribution panel, show the total on a dial without a reset, and give it to the API.

## 6. Documentation

`docs/api.md` still says API 1.3.0, with 1.3.0 and 0.6 in the setup example; the current versions are 1.5.0 and 0.8.1.

## Not for VoltCraft

* Prepayment, tariffs and cutting off debtors: an integration does this with a block of its own on the present API.
* Electric drive for Create, pumps, cookers, fridges: consumers are separate mods, see [[consumer-mod|Consumer mod]].
