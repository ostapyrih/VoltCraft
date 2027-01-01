package com.example.appliances;

import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.api.device.ElectricalDevice;
import com.ostapyrih.voltcraft.api.device.InputSpec;
import com.ostapyrih.voltcraft.api.device.OutputSpec;
import com.ostapyrih.voltcraft.api.device.RelativeSide;

import java.util.function.BiConsumer;

/** What each block of the example mod is, electrically. */
public enum Appliance {
    LAMP((be, device) -> device.input(InputSpec.resistive(230.0, () -> 60.0))),
    /** Tells the instruments how hot it is. */
    HEATER((be, device) -> device.input(InputSpec.resistive(230.0, () -> 3000.0)).temperature(() -> be.celsius)),
    /** Has a cord with a mains plug instead of terminals. */
    KETTLE((be, device) -> device.input(InputSpec.resistive(230.0, () -> 2000.0).plug().cordAt(8, 2, 16))),
    /** Double insulated, with a flat plug. */
    RADIO((be, device) -> device.input(InputSpec.constantPower(230.0, () -> 30.0).plug(PlugType.EURO))),
    /** On a USB cable: one within the 10 W of a small adapter, one far above, and one that is broken inside. */
    USB_LAMP((be, device) -> device.input(InputSpec.constantPower(5.0, () -> 5.0).plug(PlugType.USB))),
    USB_HEATER((be, device) -> device.input(InputSpec.constantPower(5.0, () -> 30.0).plug(PlugType.USB))),
    USB_SHORTED((be, device) -> device.input(InputSpec.resistive(5.0, () -> 500.0).plug(PlugType.USB))),
    /** Asks a USB-C charger for 20 V, or charges slowly from a simple adapter. */
    USB_LAPTOP((be, device) -> device.input(InputSpec.constantPower(20.0, be::laptopDemand).range(4.4, 21.0).plug(PlugType.USB_C, PlugType.USB))),
    ROUTER((be, device) -> device.input(InputSpec.constantPower(12.0, () -> 8.0).plug(PlugType.DC))),
    SOLDERING_STATION((be, device) -> device.input(InputSpec.resistive(24.0, () -> 20.0).plug(PlugType.DC))),
    /** Takes 1.9 A from any adapter with a round plug. */
    DC_TESTER((be, device) -> device.input(InputSpec.constantCurrent(12.0, () -> 1.9).range(5.0, 30.0).plug(PlugType.DC))),
    /** On wires, such as the thin cable: a strip for each voltage. */
    STRIP_12((be, device) -> device.input(InputSpec.constantCurrent(12.0, () -> 2.0).dc().range(9.0, 13.2))),
    STRIP_24((be, device) -> device.input(InputSpec.constantCurrent(24.0, () -> 1.0).dc().range(18.0, 26.4))),
    /** Three-phase motors with red plugs. */
    LATHE((be, device) -> device.input(InputSpec.constantPower(230.0, () -> 4000.0).plug(PlugType.CEE_16))),
    PRESS((be, device) -> device.input(InputSpec.constantPower(230.0, () -> 5000.0).plug(PlugType.CEE_32))),
    /** Universal power supply, 100 to 240 V, AC or DC. */
    COMPUTER((be, device) -> device.input(InputSpec.constantPower(230.0, () -> 300.0).range(100.0, 250.0))),
    /** Runs on 5 V only. */
    MINI_COMPUTER((be, device) -> device.input(InputSpec.constantPower(5.0, () -> 8.0).dc())),
    LED_PANEL((be, device) -> device.input(InputSpec.constantCurrent(24.0, () -> 2.0).dc())),
    PHONE_DOCK((be, device) -> device.input(InputSpec.constantPower(5.0, be::dockDemand).dc())),
    /** 4 kW motor on a 400 V supply; its neutral may stay unconnected. */
    THREE_PHASE_MOTOR((be, device) -> device.input(InputSpec.constantPower(230.0, () -> 4000.0)
        .threePhase(RelativeSide.BACK, RelativeSide.LEFT, RelativeSide.RIGHT, RelativeSide.FRONT))),
    AC_GENERATOR((be, device) -> device.output(OutputSpec.ac(() -> 230.0, () -> 20.0))),
    DC_GENERATOR((be, device) -> device.output(OutputSpec.dc(() -> be.outputVolts, () -> 10.0))),
    /** 230 V AC in, 12 V DC out: the input pays for the output. */
    POWER_SUPPLY((be, device) -> device
        .input(InputSpec.constantPower(230.0, be::supplyDemand).ac().range(100.0, 250.0)
            .terminals(RelativeSide.BACK, RelativeSide.LEFT))
        .output(OutputSpec.dc(() -> be.getElectricalDevice().input().isPowered() ? 12.0 : 0.0, () -> 20.0)
            .terminals(RelativeSide.FRONT, RelativeSide.RIGHT)));

    final BiConsumer<ApplianceBlockEntity, ElectricalDevice.Builder> description;

    Appliance(BiConsumer<ApplianceBlockEntity, ElectricalDevice.Builder> description) {
        this.description = description;
    }
}
