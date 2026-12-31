# It does not work

Take the [[multimeter]] and right-click the device that is dead. Then find its message here.

## What the multimeter says

| Message | What is wrong | What to do |
|---|---|---|
| No return path | one of the two wires is missing or not joined | follow both wires; the message names the screw or side where nothing is connected |
| No voltage | no source in this circuit works | start the generator, charge the battery, wait for the sun |
| It is not running | the device is switched off, without fuel or without sun | generator: fuel, then pull the cord |
| The battery is empty | – | [charge it](batteries.html#charging-a-battery-block) from the sun or from 230 V |
| Plus and minus are swapped | the wires are the wrong way round | change the two wires over |
| Voltage is too low | wrong setting, a long thin wire, or an overloaded source | check the 12/24/48 V setting, take thicker wire, switch something off |
| Voltage is too high | wrong setting or the wrong battery | check the 12/24/48 V setting |
| Wrong kind of current | AC where DC is needed, or the other way | an [inverter or a rectifier](converters.html) belongs between them |
| Short circuit | two screws are joined by a bare cable or a wrong wire | remove it. Look for bare cables that touch a side with two screws |
| Its protection has tripped | too much current, a short or a wrong voltage | remove the cause, then [reset it](safety.html#after-a-short-circuit) |
| A breaker, fuse or tripped device interrupts this circuit | a breaker is open or a fuse is burnt | right-click the breaker, change the fuse |
| No AC grid to feed | a grid-tie inverter is alone | use a pure sine or hybrid inverter |
| The battery is too cold | below 0 °C most batteries take no charge | use an LTO battery there |
| Supply not earthed | the case is joined to nothing in the ground | [earth it](safety.html#earth-in-three-steps) |
| Wet: it leaks to its case | water stands next to the device | move the water or earth the source, and do not touch the case |
| No cord joins it to a socket | – | hold a [cord](house.html#cords-and-plugs), click the device, then a socket |

## The wire does not go on

| Message | What to do |
|---|---|
| No screw for a wire here | you clicked a side without screws, often the front of an inverter. [See where they are](terminals.html) |
| This cable goes onto the L and N screws… | a mains cable does not fit plus and minus. Take single wires |
| A 230 V cable branches in a junction box or a panel | put a [[junction_box]] there |
| Something is in the way of the wire here | go around, or clear the block. A torch, a fence or a flower does not hold a wire |
| It needs a solid wall of at most 4 blocks… | the [[wall_gland]] needs whole blocks all the way and free space behind them |
| New wire, not joined to anything yet | you started away from the end. Click the loose end of the old wire first |

## The plug does not go in

| Message | What to do |
|---|---|
| The cord is too short | it reaches 3 blocks. Use an extension lead |
| This device needs: … | it accepts only the cord named there |
| This socket is taken | pull the other cord out with an empty hand |
| This cord does not fit that socket | red plugs need a red socket of the same size, a cable for 5 to 24 V needs [its own adapter](house.html#small-devices-on-5-to-24-v) in the socket |
| An extension lead has its own cord | put yours away, Shift + right-click the lead with an empty hand and click a socket |

## Other surprises

**The panel does not charge the battery.** Right-click the controller. It starts at **24V Bank**, a LiFePO₄ block needs **48V**. If you change it, press **RESET TRIP** too. Then check that the panel sees the sky, that it is day, and that panels are on the back and the battery on the front.

**The battery stopped charging.** At 100% it takes no more, as it should.

**The inverter is connected, but the sockets are dead.** Check its input setting against the battery, and whether the battery is empty.

**The inverter goes off and on again.** It is overloaded or the battery is nearly empty: it rests for 10 seconds and tries again. Switch something off or charge the battery.

**The generator burns fuel and nothing happens.** Its breaker may be open after a short. Right-click it with an empty hand.

**A wire disappeared.** It carried too much current and burnt through. Take a [thicker one](wires.html#which-wire-to-take) and add a breaker.

**The instrument says "No batteries".** Hold it, Shift + right-click, and put cells in. "Not enough cells" means it needs one more of the same kind, "Batteries are flat" that they have to be charged or replaced.

**I get a shock from a device.** It stands next to water and has no earth. [Earth it](safety.html).
