# Earth and protection

## Earth in three steps

Water next to a running device makes its case live. Earth keeps it safe.

![A generator earthed with a ground rod](images/earth.png)

```flow
!Generator, inverter or transformer ; out=E @case ; note=Click its case with yellow-green wire
ground_rod ; in=E @top ; note=At least 3 blocks deep in soil
```

1. Place a [[ground_rod]] on soil and click it with two more rods. It has to go at least **3 blocks** deep. Right-click it with an empty hand to see its depth and resistance.
2. Take any single wire and change its colour to **yellow-green**.
3. Lead it from the rod to the **source**: the generator, inverter or transformer. From there the mains cable, panel, sockets and plugs carry the earth on by themselves.

| Soil | 3 blocks deep |
|---|---|
| clay, mud | 13 Ω, very good |
| dirt, grass | 34 Ω, good |
| sand, gravel | 335 Ω, poor: go deeper or add rods. Next to water as good as dirt |
| stone | the rod does not go in |

## Which protection for what

| Part | Protects | How to reset |
|---|---|---|
| [[circuit_breaker]] | wires and devices from too much current, 32 A | right-click |
| [[residual_current_breaker]] | **you**, from a shock, and also from too much current | right-click |
| [[fuse_box]] | like a breaker, but the fuse burns once. Take [[fuse_cartridge_10a|10]], [[fuse_cartridge_16a|16]], [[fuse_cartridge_32a|32]] or [[fuse_cartridge_64a|64 A]], no more than the wire carries | right-click with a new fuse. An empty hand takes it out |
| [[distribution_panel]] | three groups of a house | click the lever |
| [[modular_panel_6|panel modules]] | too much current, a shock, or a bad voltage, as [you choose](house.html#a-panel-with-modules) | click the lever; the voltage relay comes back by itself |
| [[knife_switch]] | nothing, it is a switch | right-click |
| [[contactor_relay]] | nothing, it closes on a redstone signal | – |

![An open and a closed knife switch, an empty, a blown and a good fuse, a tripped and a closed breaker](images/switchgear.png)

You see the state from outside: a tripped breaker shows a **red** mark beside its lever, a working one green. A blown fuse has a **black** band. The blade of an open [[knife_switch]] stands up.

Put the breaker **between the source and the wire** it has to protect, in the L or plus line. A mains cable goes in at one end and out at the other, and N passes through by itself.

A [[knife_switch]] or a [[contactor_relay]] joins every single wire that touches it. Lead only plus or only L through it, never both wires. A mains cable is fine: L and N stay apart there.

> Transformers and bridge rectifiers have no protection of their own. A short circuit destroys them for good, so put a breaker in front of them.

@recipe circuit_breaker residual_current_breaker fuse_box fuse_cartridge_16a ground_rod

## Not getting killed

- **Bare live cables** shock from about 50 V. In water they reach swimmers up to 4 blocks away from 25 V.
- **Insulated wires are safe**, even under water. The **loose end** of a live one is bare: do not walk into it. Who holds a wire or wears gloves is safe.
- The [[electrician_gloves]] in either hand hold up to 1000 V, but not in water.
- A [[residual_current_breaker]] after an inverter or transformer protects what is behind it. One before it does not notice.

## After a short circuit

| Source | What to do |
|---|---|
| generators, [[rectifier_three_phase]] | remove the short, then right-click with an empty hand |
| DC converters, controller, inverters, lithium batteries | remove the short, they come back by themselves |
| transformers, [[rectifier_bridge]] | burnt out, make a new one |

If a converter, inverter or controller stays tripped, for example after a wrong voltage, fix the cause and Shift + right-click it with an empty hand, or press **RESET TRIP** in its window.
