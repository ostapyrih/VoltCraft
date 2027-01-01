package com.ostapyrih.voltcraft.datagen;

import com.ostapyrih.voltcraft.Voltcraft;
import net.neoforged.neoforge.common.data.LanguageProvider;
import net.minecraft.data.PackOutput;
import com.ostapyrih.voltcraft.item.VoltcraftItems;

/**
 * Generates en_us.json translations for all VoltCraft blocks, items, and creative tabs.
 */
public class VoltcraftEnglishLanguageProvider extends LanguageProvider {

    public VoltcraftEnglishLanguageProvider(PackOutput output) {
        super(output, Voltcraft.MOD_ID, "en_us");
    }

    @Override
    protected void addTranslations() {
        add("subtitles.voltcraft.generator_pull", "Generator cord pulled");
        add("subtitles.voltcraft.generator_start", "Generator starts");
        add("subtitles.voltcraft.generator_idle", "Generator idles");
        add("subtitles.voltcraft.generator_load", "Generator works hard");
        add("subtitles.voltcraft.generator_stop", "Generator stops");
        add("subtitles.voltcraft.generator_stall", "Generator runs dry");
        add("subtitles.voltcraft.generator_refuel", "Generator refuelled");
        add("subtitles.voltcraft.hand_crank", "Crank turns");
        add("subtitles.voltcraft.transformer_hum", "Transformer hums");
        add("subtitles.voltcraft.inverter_fan", "Fan whirs");
        add("subtitles.voltcraft.breaker_switch", "Breaker clicks");
        add("subtitles.voltcraft.breaker_trip", "Breaker trips");
        add("subtitles.voltcraft.wall_switch", "Switch clicks");
        add("subtitles.voltcraft.knife_switch_close", "Knife switch closes");
        add("subtitles.voltcraft.knife_switch_open", "Knife switch opens");
        add("subtitles.voltcraft.contactor_close", "Contactor closes");
        add("subtitles.voltcraft.contactor_open", "Contactor opens");
        add("subtitles.voltcraft.fuse_insert", "Fuse inserted");
        add("subtitles.voltcraft.fuse_blow", "Fuse blows");
        add("subtitles.voltcraft.plug_in", "Plug pushed in");
        add("subtitles.voltcraft.plug_out", "Plug pulled out");
        add("subtitles.voltcraft.short_circuit", "Short circuit cracks");
        add("subtitles.voltcraft.electric_shock", "Something gets shocked");
        add("subtitles.voltcraft.wire_burn", "Wire burns through");
        add("subtitles.voltcraft.wire_lay", "Wire laid");
        add("subtitles.voltcraft.wire_cut", "Wire cut");
        add("subtitles.voltcraft.ground_rod", "Ground rod driven in");
        add("block.voltcraft.generator.no_fuel", "No fuel: it will not start.");

        // Creative Tabs
        add("itemGroup.voltcraft.materials", "VoltCraft: Materials & Metallurgy");
        add("itemGroup.voltcraft.components", "VoltCraft: Electronics & Components");
        add("itemGroup.voltcraft.grid", "VoltCraft: Power & Grid");

        registerBlock("ore_bauxite", "Bauxite Ore");
        registerBlock("deepslate_ore_bauxite", "Deepslate Bauxite Ore");
        registerBlock("ore_galena", "Galena Ore");
        registerBlock("deepslate_ore_galena", "Deepslate Galena Ore");
        registerBlock("ore_sphalerite", "Sphalerite Ore");
        registerBlock("deepslate_ore_sphalerite", "Deepslate Sphalerite Ore");
        registerBlock("ore_spodumene", "Spodumene Ore");
        registerBlock("deepslate_ore_spodumene", "Deepslate Spodumene Ore");
        registerBlock("ore_pentlandite", "Pentlandite Ore");
        registerBlock("deepslate_ore_pentlandite", "Deepslate Pentlandite Ore");
        registerBlock("ore_high_purity_quartz", "High-Purity Quartz Ore");
        registerBlock("deepslate_ore_quartz", "Deepslate Quartz Ore");

        // Conductors & Cables
        add("item.voltcraft.cable_copper_bare", "Bare Copper Wire");
        add("item.voltcraft.cable_gold_bus", "Gold Contact Wire");
        add("item.voltcraft.cable_copper_insulated", "Copper Wire 2.5 mm\u00b2");
        add("item.voltcraft.cable_copper_heavy", "Copper Wire 16 mm\u00b2");
        add("item.voltcraft.cable_copper_50", "Copper Wire 50 mm\u00b2");
        add("item.voltcraft.cable_mains", "Mains Cable 3 x 2.5 mm\u00b2");
        registerBlock("cable_steel_fence", "Electric Fence Wire");
        registerBlock("cable_nichrome_heating", "Heating Wire");
        add("item.voltcraft.wire.hint.rating.1", "Up to %s A: %s at %s V");
        add("item.voltcraft.wire.hint.rating.2", "Up to %s A: %s at %s V, %s at %s V");
        add("item.voltcraft.cable_copper_insulated.hint", "For solar panels, small batteries and three phases");
        add("item.voltcraft.cable_copper_heavy.hint", "From a battery to an inverter: 2 kW at 24 V, 4 kW at 48 V");
        add("item.voltcraft.cable_copper_50.hint", "From a battery to a large inverter: 5 or 8 kW at 48 V");
        add("block.voltcraft.cable_steel_fence.hint", "Shocks and pushes back whoever touches it while it is live. Not a power line");
        add("block.voltcraft.cable_nichrome_heating.hint", "Gets hot under current, up to 8 A: melts snow and ice, burns on touch");

        // Switchgear & Safety Hardware
        registerBlock("copper_busbar", "Copper Busbar");
        registerBlock("junction_box", "Junction Box");
        registerBlock("wiring", "Wiring");
        registerBlock("light_switch", "Wall Switch");
        registerBlock("junction_box_outdoor", "Outdoor Junction Box");
        registerBlock("switch_two_way", "Two-Way Switch");
        registerBlock("switch_crossover", "Crossover Switch");
        registerBlock("dimmer", "Dimmer");
        registerBlock("timer_switch", "Timer Switch");
        registerBlock("socket_outdoor", "Outdoor Socket");
        registerBlock("socket_meter", "Metering Socket");
        registerBlock("modular_panel_6", "Modular Panel (6 places)");
        registerBlock("modular_panel_12", "Modular Panel (12 places)");
        add("item.voltcraft.panel_module_b6", "B6 Breaker Module");
        add("item.voltcraft.panel_module_b10", "B10 Breaker Module");
        add("item.voltcraft.panel_module_b16", "B16 Breaker Module");
        add("item.voltcraft.panel_module_b25", "B25 Breaker Module");
        add("item.voltcraft.panel_module_b32", "B32 Breaker Module");
        add("item.voltcraft.panel_module_b40", "B40 Breaker Module");
        add("item.voltcraft.panel_module_c6", "C6 Breaker Module");
        add("item.voltcraft.panel_module_c10", "C10 Breaker Module");
        add("item.voltcraft.panel_module_c16", "C16 Breaker Module");
        add("item.voltcraft.panel_module_c25", "C25 Breaker Module");
        add("item.voltcraft.panel_module_c32", "C32 Breaker Module");
        add("item.voltcraft.panel_module_c40", "C40 Breaker Module");
        add("item.voltcraft.panel_module_residual_30", "Residual-Current Module 30 mA");
        add("item.voltcraft.panel_module_residual_100", "Residual-Current Module 100 mA");
        add("item.voltcraft.panel_module_voltage_relay", "Voltage Relay");
        add("voltcraft.module.b6", "B6");
        add("voltcraft.module.b10", "B10");
        add("voltcraft.module.b16", "B16");
        add("voltcraft.module.b25", "B25");
        add("voltcraft.module.b32", "B32");
        add("voltcraft.module.b40", "B40");
        add("voltcraft.module.c6", "C6");
        add("voltcraft.module.c10", "C10");
        add("voltcraft.module.c16", "C16");
        add("voltcraft.module.c25", "C25");
        add("voltcraft.module.c32", "C32");
        add("voltcraft.module.c40", "C40");
        add("voltcraft.module.residual_30", "30 mA leakage");
        add("voltcraft.module.residual_100", "100 mA leakage");
        add("voltcraft.module.voltage_relay", "voltage relay");
        add("block.voltcraft.switch_two_way.hint", "Two of them work one lamp from two places. Middle screw: supply or lamp. Outer screws: the two wires between the switches");
        add("block.voltcraft.switch_crossover.hint", "Goes between two two-way switches for every further place. Left screws: wires from one side. Right screws: wires to the other");
        add("block.voltcraft.dimmer.hint", "Up to %s W of lamps. Click the top: brighter, the bottom: darker, the middle: on or off. Transformers and motors run hot behind it");
        add("block.voltcraft.timer_switch.hint", "Click the window to set the hours, the key to switch by hand");
        add("block.voltcraft.socket_meter.hint", "Shows W and kWh of the plug. Click the window to count from zero");
        add("voltcraft.single_wires_only", "For single wires, not for a cable");
        add("voltcraft.clamp.common", "Common (supply or lamp)");
        add("voltcraft.clamp.traveller", "To the other switch, %s");
        add("voltcraft.clamp.traveller_in", "From one switch, %s");
        add("voltcraft.clamp.traveller_out", "To the other switch, %s");
        add("voltcraft.clamp.line_1", "Supply or lamp, 1");
        add("voltcraft.clamp.line_2", "Supply or lamp, 2");
        add("voltcraft.dimmer.level", "%s%%");
        add("voltcraft.dimmer.off", "Off");
        add("voltcraft.meter_socket.reset", "Counting from zero");
        add("voltcraft.timer.on", "On at");
        add("voltcraft.timer.off", "Off at");
        add("voltcraft.panel.tripped", "tripped");
        add("voltcraft.modular_panel.main", "Whole house");
        add("voltcraft.modular_panel.group.1", "Group 1 (cable on the left)");
        add("voltcraft.modular_panel.group.2", "Group 2 (cable below)");
        add("voltcraft.modular_panel.group.3", "Group 3 (cable on the right)");
        add("voltcraft.modular_panel.place", "free place");
        add("voltcraft.modular_panel.empty", "Free place: put a module in");
        add("voltcraft.modular_panel.taken", "This place is taken. Pliers take a module out");
        add("voltcraft.modular_panel.replaced", "Panel replaced, its wires stay");
        add("voltcraft.modular_panel.hint", "Top rail: %s places for the whole house. Bottom rail: 3 groups of %s. A rail part without a module is open");
        add("voltcraft.modular_panel.hint.groups", "Group 1 feeds the cable on the left, 2 the one below, 3 the one on the right. Modules of one group follow each other on the same cable");
        add("voltcraft.modular_panel.hint.replace", "Click an older panel with it to replace that one; the wires stay");
        add("voltcraft.voltage_relay.low", "Off below");
        add("voltcraft.voltage_relay.high", "Off above");
        add("voltcraft.voltage_relay.delay", "Back on after");
        add("voltcraft.voltage_relay.on", "on, %s V");
        add("voltcraft.voltage_relay.off", "off, %s V");
        add("voltcraft.voltage_relay.waits", "%s V, on in %s s");
        add("item.voltcraft.panel_module.breaker", "%s A. Opens at once at %s A, slowly above its rating");
        add("item.voltcraft.panel_module.relay", "Opens at a bad voltage and closes again by itself. Needs the neutral in the panel");
        add("item.voltcraft.panel_module.residual", "Opens when %s mA leak away. Does not protect against overload");
        add("item.voltcraft.panel_module.hint", "Click a free place of a modular panel");
        add("voltcraft.shock.loose_end", "You touched the bare end of a live wire");
        add("item.voltcraft.multimeter.open_switch", "Open on the way: %s at %s");
        registerBlock("wall_gland", "Wall Cable Gland");
        add("block.voltcraft.wall_gland.hint", "Takes wires through a wall of up to %s blocks. Click the wall: the other side appears by itself");
        add("block.voltcraft.wall_gland.blocked", "It needs a solid wall of at most %s blocks and free space behind it");
        registerBlock("socket_single", "Wall Socket");
        registerBlock("socket_double", "Double Wall Socket");
        registerBlock("socket_cee_16", "Three-Phase Socket 16 A");
        registerBlock("socket_cee_32", "Three-Phase Socket 32 A");
        registerBlock("extension_lead_5", "Extension Lead (5 m)");
        registerBlock("extension_lead_10", "Extension Lead (10 m)");
        registerBlock("distribution_panel", "Distribution Panel");
        registerBlock("energy_meter", "Energy Meter");
        add("block.voltcraft.energy_meter.hint", "Supply on top, the house on the other edges");
        add("block.voltcraft.energy_meter.reading", "%s kWh, now %s W");
        add("block.voltcraft.energy_meter.total", "On the dial: %s kWh");
        add("block.voltcraft.socket.hint", "230 V, 16 A. Join it to a device with a cord");
        add("block.voltcraft.socket_three_phase.hint", "230/400 V, %s A. Wires: brown L1, black L2, grey L3, blue neutral, yellow-green earth");
        add("block.voltcraft.extension_lead.hint", "4 outlets on a cord of %s blocks. 16 A; burns above 20 A");
        add("item.voltcraft.wire.colored", "%s (%s)");
        add("item.voltcraft.wire.hint.color", "Sneak + right-click in the air: another colour");
        add("item.voltcraft.wire.hint.lead", "Click a terminal, lead the wire click by click, click the other terminal");
        add("item.voltcraft.wire.hint.lay", "The outline shows the next piece: green goes on from your wire, white begins a new one. It joins only what you click. Click a wire to go on from it or to branch it, whatever its colour and size");
        add("voltcraft.lead.start", "Wire fixed. Lead it on, then click the terminal it goes to");
        add("voltcraft.lead.start_at", "Wire fixed to %s. Lead it on, then click the terminal it goes to");
        add("voltcraft.lead.done", "Connected");
        add("voltcraft.lead.done_at", "Connected to %s");
        add("voltcraft.clamp.brown", "L (live)");
        add("voltcraft.clamp.black", "L2");
        add("voltcraft.clamp.grey", "L3");
        add("voltcraft.clamp.blue", "N (neutral)");
        add("voltcraft.lead.no_terminal", "No screw for a wire here. Look for the screws on the other sides");
        add("voltcraft.lead.no_mains_terminal", "This cable goes onto the L and N screws, a wall socket, a switch, a box or a panel");
        add("voltcraft.lead.no_room", "Something is in the way of the wire here");
        add("voltcraft.lead.branch_mains", "A cable with two cores branches in a junction box");
        add("voltcraft.lead.separate", "New wire, not joined to anything yet");
        add("item.voltcraft.cable_mains.hint", "Live, neutral and earth in one cable");
        add("voltcraft.wire.red", "red");
        add("voltcraft.wire.black", "black");
        add("voltcraft.wire.brown", "brown");
        add("voltcraft.wire.blue", "blue");
        add("voltcraft.wire.grey", "grey");
        add("voltcraft.wire.earth", "yellow-green");
        add("voltcraft.wire.earth.use", "For the earth: from a ground rod to cases, boxes and panels");
        registerBlock("ground_rod", "Ground Rod");
        add("block.voltcraft.ground_rod.hint", "Place on soil, then add sections: at least %s blocks deep");
        add("block.voltcraft.ground_rod.ohms", "Ground rod: %s blocks deep, %s \u03a9");
        add("block.voltcraft.ground_rod.shallow", "Ground rod: %s blocks deep, needs %s to work");
        add("block.voltcraft.ground_rod.stuck", "It does not go any deeper");
        add("voltcraft.shock.case", "The case of this wet device is live: earth it or keep it dry");
        add("voltcraft.wire.red.use", "Usual for + (plus). The colour is only for looks");
        add("voltcraft.wire.black.use", "Usual for \u2212 (minus) or L2. The colour is only for looks");
        add("voltcraft.wire.brown.use", "Usual for L (live) or L1. The colour is only for looks");
        add("voltcraft.wire.blue.use", "Usual for N (neutral). The colour is only for looks");
        add("voltcraft.wire.grey.use", "Usual for L3. The colour is only for looks");
        add("voltcraft.plug.taken", "Plug in hand: click an outlet");
        add("voltcraft.plug.in", "Plugged in");
        add("voltcraft.plug.wrong_volts", "Plugged in, but it gives %s V and this device is made for %s V");
        add("voltcraft.plug.none", "Take a cord in your hand, click a device and then a socket");
        add("voltcraft.plug.itself", "It cannot power itself");
        add("voltcraft.plug.wrong_socket", "This cord does not fit that socket");
        add("voltcraft.plug.too_far", "The cord is too short");
        add("voltcraft.plug.out", "Cord pulled out");
        add("voltcraft.plug.device_first", "Cord in the device: now click a socket, up to %s blocks away");
        add("voltcraft.plug.socket_first", "Cord in the socket: now click the device, up to %s blocks away");
        add("voltcraft.plug.occupied", "This socket is taken. Click it with an empty hand to pull the plug");
        add("voltcraft.plug.has_cord", "It is plugged in already. Sneak + click it with an empty hand to pull the cord");
        add("voltcraft.plug.needs", "This device needs: %s");
        add("voltcraft.plug.wrong_cord", "This cord does not fit the device");
        add("voltcraft.plug.own_cord", "An extension lead has its own cord: sneak + click it with an empty hand");
        add(VoltcraftItems.CORD_EURO, "Thin Mains Cord (flat plug, 2.5A)");
        add(VoltcraftItems.CORD_USB, "USB Cable (5V)");
        add(VoltcraftItems.ADAPTER_USB, "USB Adapter (230V to 5V, 2A)");
        add(VoltcraftItems.CORD_USB_C, "USB-C Cable (5 to 20V)");
        add(VoltcraftItems.CORD_DC, "DC Cord (round plug, 9 to 24V)");
        add(VoltcraftItems.ADAPTER_USB_C, "USB-C Charger (230V to 5, 9, 15 or 20V, 100W)");
        add(VoltcraftItems.ADAPTER_DC_9, "Power Adapter (230V to 9V, 2A)");
        add(VoltcraftItems.ADAPTER_DC_12, "Power Adapter (230V to 12V, 2A)");
        add(VoltcraftItems.ADAPTER_DC_16, "Power Adapter (230V to 16V, 2A)");
        add(VoltcraftItems.ADAPTER_DC_18, "Power Adapter (230V to 18V, 2A)");
        add(VoltcraftItems.ADAPTER_DC_21, "Power Adapter (230V to 21V, 2A)");
        add(VoltcraftItems.ADAPTER_DC_24, "Power Adapter (230V to 24V, 2A)");
        add(VoltcraftItems.CORD_SOLAR, "Solar Lead (two-pole, 15A)");
        registerBlock("solar_panel_folding_25", "Folding Solar Panel (25W)");
        registerBlock("solar_panel_folding_50", "Folding Solar Panel (50W)");
        registerBlock("solar_panel_folding_100", "Folding Solar Panel (100W)");
        add("block.voltcraft.solar_panel_folding.usb", "Two USB ports of 5 V. Lay it under the open sky");
        add("block.voltcraft.solar_panel_folding.lead", "18 V through a solar lead for a power station");
        add("block.voltcraft.solar_panel_folding.status", "The sun gives %s W, in use: %s W");
        registerBlock("power_bank_37", "Power Bank (10Ah, 37Wh)");
        registerBlock("power_bank_74", "Power Bank (20Ah, 74Wh)");
        add("item.voltcraft.power_bank.on", "On: charges the devices you carry");
        add("item.voltcraft.power_bank.off", "Off");
        add("item.voltcraft.power_bank.hint", "Click in the air: on or off. Click the ground: put it down and use its USB ports");
        add("block.voltcraft.portable_power.status", "%s %%, %s Wh left. In %s W, out %s W");
        add("block.voltcraft.portable_power.charge", "Charge: %s %% (%s of %s Wh)");
        add("block.voltcraft.portable_power.health", "Health: %s %%");
        add("block.voltcraft.portable_power.cold", "Too cold to charge");
        registerBlock("power_station_256", "Power Station (256Wh, 300W)");
        registerBlock("power_station_1024", "Power Station (1kWh, 1800W)");
        registerBlock("power_station_3600", "Power Station on Wheels (3.6kWh, 3600W)");
        add("block.voltcraft.portable_power.sun_volts", "Too many volts on the solar input");
        add("block.voltcraft.portable_power.sun_reversed", "Plus and minus of the solar input are swapped");
        add("block.voltcraft.portable_power.reset", "Sockets on again");
        add("block.voltcraft.portable_power.tripped", "Sockets off after an overload: click to reset");
        add("block.voltcraft.solar_panel.sun", "Light: %s W/m²");
        add("block.voltcraft.solar_panel.shaded", "Light: %s W/m², %s%% in shade");
        add("block.voltcraft.solar_panel.flat", "The panel lies flat");
        add("block.voltcraft.solar_panel.tilt", "The panel leans %s° to the %s");
        for (String way : new String[]{"north", "east", "south", "west"}) {
            add("block.voltcraft.solar_panel." + way, way);
        }
        add("block.voltcraft.portable_power.heavy", "Heavy: it slows you down");
        add("item.voltcraft.adapter.hint", "Click a 230 V socket, then join a device to it with: %s");
        add("item.voltcraft.cord.hint_dc", "Click a device and its adapter in a socket, up to %s blocks apart");
        add("item.voltcraft.cable_low_voltage", "Low-Voltage Cable 2 x 0.5 mm\u00b2");
        add("item.voltcraft.cable_low_voltage.hint", "Plus and minus in one thin cable, for small things on 5 to 24 V");
        add("voltcraft.lead.no_dc_terminal", "This cable goes onto + and \u2212 screws, a USB socket for batteries, a DC terminal, a switch or a box");
        registerBlock("socket_usb", "USB Wall Socket (230V)");
        add("block.voltcraft.socket_usb.hint", "Wires of 230 V in, two USB ports of 5 V, 3 A together");
        registerBlock("socket_usb_dc", "USB Socket for Batteries (12V/24V)");
        add("block.voltcraft.socket_usb_dc.hint", "Plus and minus of 9 to 32 V in, two USB ports of 5 V, 3 A together");
        registerBlock("dc_terminal", "DC Terminal");
        add("block.voltcraft.dc_terminal.hint", "The round plug of an adapter goes in, wires for + and \u2212 go out");
        add("voltcraft.plug.adapter_in", "Adapter in the socket: now join a device to it with its cable");
        add("voltcraft.plug.adapter_out", "Adapter pulled out");
        add("voltcraft.plug.wrong_adapter", "The adapter does not fit that socket");
        add(VoltcraftItems.CORD_SCHUKO, "Mains Cord (earthed plug, 16A)");
        add(VoltcraftItems.CORD_CEE_16, "Three-Phase Cord (red plug, 16A)");
        add(VoltcraftItems.CORD_CEE_32, "Heavy Three-Phase Cord (large red plug, 32A)");
        add("item.voltcraft.cord.rating", "Rated %s A, burns above about %s A");
        add("item.voltcraft.cord.no_earth", "No earth core");
        add("item.voltcraft.cord.hint", "Click a device and a socket, up to %s blocks apart");
        add("voltcraft.panel.main", "Main breaker, 32 A: %s");
        add("voltcraft.panel.group", "Group %s, 16 A: %s");
        add("voltcraft.panel.on", "on");
        add("voltcraft.panel.off", "off");
        registerBlock("knife_switch", "Manual Knife Switch");
        registerBlock("circuit_breaker", "Resettable Circuit Breaker");
        registerBlock("residual_current_breaker", "Residual-Current Breaker");
        registerBlock("fuse_box", "Cartridge Fuse Box");
        add("block.voltcraft.fuse_box.fitted", "%s A fuse fitted");
        add("block.voltcraft.fuse_box.removed", "Fuse removed: the circuit is open");
        add("block.voltcraft.fuse_box.empty", "No fuse: right-click with a cartridge");
        add(VoltcraftItems.FUSE_CARTRIDGE_10A, "10 A Fuse Cartridge");
        add(VoltcraftItems.FUSE_CARTRIDGE_16A, "16 A Fuse Cartridge");
        add(VoltcraftItems.FUSE_CARTRIDGE_32A, "32 A Fuse Cartridge");
        add(VoltcraftItems.FUSE_CARTRIDGE_64A, "64 A Fuse Cartridge");
        add("item.voltcraft.fuse_cartridge.hint", "Right-click a fuse box to fit it");
        registerBlock("contactor_relay", "Electromagnetic Contactor Relay");

        // Stationary Energy Storage Systems (BESS)
        registerBlock("battery_block_lifepo4", "LiFePO4 Battery Block (48V 100Ah)");
        registerBlock("battery_block_lead_acid", "Heavy Lead-Acid Battery Bank (12V 120Ah)");
        registerBlock("battery_block_lto", "Lithium-Titanate (LTO) Block (24V 60Ah)");
        registerBlock("battery_rack_modular", "Modular 18650 Battery Rack");
        registerBlock("battery_charger_mains", "Battery Block Charger (230V AC, 1500W)");
        registerBlock("battery_bench", "Battery Test Bench (230V AC)");
        add("block.voltcraft.battery_bench.no_supply", "No supply: plug it into a 230 V socket");
        add("block.voltcraft.battery_bench.empty", "Put in a cell or a tool");
        add("block.voltcraft.battery_bench.charge", "Charge");
        add("block.voltcraft.battery_bench.health", "Health");
        add("block.voltcraft.battery_bench.capacity", "mAh left");
        add("block.voltcraft.battery_bench.resistance", "m\u03a9");
        add("block.voltcraft.battery_bench.volts", "V");
        add("block.voltcraft.battery_bench.charging", "Charging: %s A per cell, %s W");
        add("block.voltcraft.battery_bench.resting", "Not charging");
        registerBlock("battery_charger", "Cell Charger (USB, 4 bays)");
        registerBlock("capacitor_bank", "Capacitor Bank (100mF, 600V DC)");
        add("block.voltcraft.battery_charger.full", "Full");
        add("block.voltcraft.battery_charger.no_supply", "No supply: needs a USB adapter");
        add("block.voltcraft.battery_charger.undervoltage", "Voltage too low: overloaded");
        registerBlock("battery_block_nimh", "NiMH Battery Pack Block (24V 50Ah)");
        registerBlock("battery_block_nicd", "NiCd Battery Pack Block (24V 30Ah)");

        // Power Conversion: DC Converter
        registerBlock("converter_dc", "DC Converter (5-48V, 50A)");

        // Power Conversion: Transformer
        registerBlock("transformer_ac", "Transformer (230V / 24V AC, 5kVA)");

        // Power Conversion: AC-DC Rectifiers
        registerBlock("rectifier_bridge", "Full-Wave Bridge Rectifier");
        registerBlock("rectifier_active_synchronous", "Active Synchronous Rectifier");
        registerBlock("rectifier_three_phase", "Three-Phase Bridge Rectifier (400V AC to 540V DC)");

        // Power Conversion: DC-AC Inverters
        registerBlock("inverter_modified_sine", "Modified Sine Wave Inverter (1500W)");
        registerBlock("inverter_pure_sine", "Pure Sine Wave SPWM Inverter (5000W)");
        registerBlock("inverter_grid_tie", "Synchronous Grid-Tie Inverter (6000W)");
        registerBlock("inverter_hybrid_ess", "Hybrid Multi-Mode Inverter ESS (8000W)");

        // Power Conversion: 230V AC to E Energy Bridge
        registerBlock("converter_eu", "Rotary Energy Bridge (230V AC to FE)");
        registerBlock("converter_fe", "Energy Bridge (FE to 230V AC, 3000W)");

        // Power Generation & Renewable Systems
        registerBlock("solar_panel_monocrystalline", "Monocrystalline PERC Solar Panel (215W)");
        registerBlock("solar_panel_polycrystalline", "Polycrystalline Solar Panel (170W)");
        registerBlock("solar_panel_thin_film", "Thin-Film CdTe Solar Panel (150W)");
        registerBlock("solar_panel_concentrator", "Concentrated Photovoltaic Panel (320W CPV)");
        registerBlock("charge_controller_mppt", "MPPT Solar Charge Controller (60A)");
        registerBlock("generator_hand_crank", "Hand-Crank DC Dynamo (100W)");
        registerBlock("generator_portable_inverter", "Portable Inverter Generator (1.8kW 230V AC)");
        registerBlock("generator_three_phase", "Three-Phase Generator (6kW 400V AC)");

        // Testing & Creative Hardware
        registerBlock("creative_generator", "Creative Power Generator");
        registerBlock("creative_load", "Creative Electrical Load");

        // Instruments
        add(VoltcraftItems.MULTIMETER, "Digital Multimeter");
        add(VoltcraftItems.CLAMP_METER, "Clamp Meter");
        add("item.voltcraft.clamp_meter.hint.measure", "Right-click a single wire to clamp it");
        add("item.voltcraft.clamp_meter.reading", "%s A %s   max %s A");
        add("item.voltcraft.clamp_meter.mains", "0 A: the currents in a cable with two cores cancel out. Clamp a single wire");
        add("item.voltcraft.clamp_meter.not_a_wire", "The clamp only fits around a wire");
        add("item.voltcraft.clamp_meter.off", "Clamp removed");
        add(VoltcraftItems.OSCILLOSCOPE_TABLET, "Oscilloscope Tablet");
        add("item.voltcraft.oscilloscope_tablet.hint.measure", "Right-click a wire or a device to see its waveform");
        add("item.voltcraft.oscilloscope_tablet.distortion", "THD %s%%");
        add("item.voltcraft.oscilloscope_tablet.crest", "Peak %s V");
        add("item.voltcraft.oscilloscope_tablet.ripple", "Ripple %s%%");
        add(VoltcraftItems.THERMAL_IMAGING_CAMERA, "Thermal Imaging Camera");
        add("item.voltcraft.thermal_imaging_camera.hint.measure", "Hold right-click to see temperatures");
        add(VoltcraftItems.WIRE_STRIPPER_PLIERS, "Wire Stripper Pliers");
        add("item.voltcraft.wire_stripper_pliers.hint", "Right-click a wire near its end to cut or join it there");
        add("item.voltcraft.wire_stripper_pliers.cut", "Cut");
        add("item.voltcraft.wire_stripper_pliers.joined", "Joined");
        add("item.voltcraft.wire_stripper_pliers.no_free_end", "Both ends are in use: cut one first");
        add("item.voltcraft.wire_stripper_pliers.nothing_there", "Nothing to join on this side");
        add(VoltcraftItems.ELECTRICIAN_GLOVES, "Insulated Electrician's Gloves");
        add("item.voltcraft.electrician_gloves.hint", "Hold in either hand: no shock up to 1000 V. Useless in water");
        add("death.attack.voltcraft.electric_shock", "%1$s was electrocuted");
        add("death.attack.voltcraft.electric_shock.player", "%1$s was electrocuted whilst fighting %2$s");
        add("item.voltcraft.multimeter.bay.no_cells", "No batteries: sneak + right-click to insert");
        add("item.voltcraft.multimeter.bay.incomplete", "Not enough cells");
        add("item.voltcraft.multimeter.bay.flat", "Batteries are flat");
        add("item.voltcraft.multimeter.bay.frozen", "Batteries are too cold to work");
        add("tooltip.voltcraft.cell.frozen", "Frozen: gives no current until it warms up");
        add("tooltip.voltcraft.cell.too_cold_to_charge", "Too cold to charge");
        add("item.voltcraft.multimeter.bay.sizes", "%sx %s");
        add("voltcraft.cell_size.aa", "AA: alkaline, Zn-C, NiMH, NiCd");
        add("voltcraft.cell_size.aaa", "AAA: alkaline, NiMH");
        add("voltcraft.cell_size.li_ion_18650", "18650 Li-Ion");
        add("voltcraft.cell_size.li_ion_21700", "21700 Li-Ion");
        add("voltcraft.cell_size.cr2032", "CR2032");
        add("voltcraft.cell_size.li_socl2", "Li-SOCl2");
        add("voltcraft.terminal.in", "Input: %s");
        add("voltcraft.terminal.out", "Output: %s");
        add("voltcraft.terminal.high", "230 V side: %s");
        add("voltcraft.terminal.low", "24 V side: %s");
        add("voltcraft.terminal.positive", "+ (plus, DC)");
        add("voltcraft.terminal.negative", "\u2212 (minus, DC)");
        add("voltcraft.terminal.live", "L (live, AC)");
        add("voltcraft.terminal.line_1", "L1 (line 1, AC)");
        add("voltcraft.terminal.line_2", "L2 (line 2, AC)");
        add("voltcraft.terminal.line_3", "L3 (line 3, AC)");
        add("voltcraft.terminal.neutral", "N (neutral, AC)");
        add("voltcraft.terminal.positive_or_live", "+ or L");
        add("voltcraft.terminal.negative_or_neutral", "\u2212 or N");
        add("voltcraft.terminal.contact", "Contact, either way round");
        add("voltcraft.terminal.energy", "FE port");
        add("item.voltcraft.multimeter.supply", "Supply: %s");
        add("item.voltcraft.multimeter.hint.measure", "Right-click a cable or a device to measure");
        add("item.voltcraft.multimeter.hint.bay", "Sneak + right-click: batteries");
        add("item.voltcraft.multimeter.earth", "Earthed: %s \u03a9");
        add("item.voltcraft.multimeter.to_earth", "%s to earth");
        add("item.voltcraft.multimeter.wet_floating", "Wet: it leaks to its case, but the supply is not earthed");
        add("item.voltcraft.multimeter.floating", "Supply not earthed: lead an earth wire from a ground rod to this case");
        add("item.voltcraft.multimeter.wet_case", "Wet: it leaks to its case, %s to ground");
        add("item.voltcraft.multimeter.nothing", "Not part of a circuit");
        add("item.voltcraft.multimeter.from_last", "%s to last point");
        add("item.voltcraft.multimeter.ripple", "ripple %s%%");
        add("item.voltcraft.multimeter.takes", "takes %s W");
        add("item.voltcraft.multimeter.gives", "gives %s W");
        add("item.voltcraft.multimeter.input", "Input: %s");
        add("item.voltcraft.multimeter.output", "Output: %s");
        add("item.voltcraft.multimeter.loose_end", "No return path: nothing is connected to %s on the %s side");
        add("item.voltcraft.multimeter.unplugged", "No cord joins it to a socket");
        add("item.voltcraft.multimeter.side.north", "north");
        add("item.voltcraft.multimeter.side.south", "south");
        add("item.voltcraft.multimeter.side.east", "east");
        add("item.voltcraft.multimeter.side.west", "west");
        add("item.voltcraft.multimeter.side.up", "upper");
        add("item.voltcraft.multimeter.side.down", "lower");
        add("item.voltcraft.multimeter.fault.tripped", "Its protection has tripped: reset it");
        add("item.voltcraft.multimeter.fault.short_circuit", "Short circuit: the two sides are joined by a bare conductor");
        add("item.voltcraft.multimeter.fault.not_running", "It is not running: switched off, not started, out of fuel or without sun");
        add("item.voltcraft.multimeter.fault.empty", "The battery is empty");
        add("item.voltcraft.multimeter.fault.too_cold", "The battery is too cold");
        add("item.voltcraft.multimeter.fault.no_grid", "No AC grid to feed: another source must keep the line alive");
        add("item.voltcraft.multimeter.fault.no_return_path", "No return path: a wire is missing or a switch is open");
        add("item.voltcraft.multimeter.fault.protection_open", "A breaker, fuse or tripped device interrupts this circuit");
        add("item.voltcraft.multimeter.fault.no_voltage", "No voltage: no source in this circuit is working");
        add("item.voltcraft.multimeter.fault.wrong_current", "Wrong kind of current: this input does not take it (AC or DC)");
        add("item.voltcraft.multimeter.fault.reversed", "Plus and minus are swapped");
        add("item.voltcraft.multimeter.fault.undervoltage", "Voltage is too low for this device");
        add("item.voltcraft.multimeter.fault.overvoltage", "Voltage is too high for this device");

        // Raw Ores
        add(VoltcraftItems.RAW_BAUXITE, "Raw Bauxite");
        add(VoltcraftItems.RAW_GALENA, "Raw Galena");
        add(VoltcraftItems.RAW_SPHALERITE, "Raw Sphalerite");
        add(VoltcraftItems.RAW_SPODUMENE, "Raw Spodumene");
        add(VoltcraftItems.RAW_PENTLANDITE, "Raw Pentlandite");

        // Refined Metals & Mineral Dusts
        add(VoltcraftItems.ALUMINUM_INGOT, "Aluminum Ingot");
        add(VoltcraftItems.LEAD_INGOT, "Lead Ingot");
        add(VoltcraftItems.ZINC_INGOT, "Zinc Ingot");
        add(VoltcraftItems.LITHIUM_INGOT, "Lithium Ingot");
        add(VoltcraftItems.NICKEL_INGOT, "Nickel Ingot");
        add(VoltcraftItems.SILVER_INGOT, "Silver Ingot");
        add(VoltcraftItems.SILVER_NUGGET, "Silver Nugget");
        add(VoltcraftItems.PURE_SILICA_DUST, "High-Purity Silica Dust");

        // Engineering Alloys & Insulation
        add(VoltcraftItems.NICHROME_INGOT, "Nichrome Ingot");
        add(VoltcraftItems.FUSE_ALLOY_INGOT, "Eutectic Fuse Alloy Ingot");
        add(VoltcraftItems.RUBBER_SHEET, "Vulcanized Rubber Dielectric Sheet");

        // Semiconductors & Photovoltaics
        add(VoltcraftItems.SILICON_BOULE, "Monocrystalline Silicon Boule");
        add(VoltcraftItems.SILICON_WAFER, "Polished Silicon Wafer");
        add(VoltcraftItems.DOPED_WAFER_P, "P-Doped Silicon Wafer");
        add(VoltcraftItems.DOPED_WAFER_N, "N-Doped Silicon Wafer");
        add(VoltcraftItems.PHOTOVOLTAIC_CELL, "Photovoltaic Solar Cell");

        // Power Electronics & Discrete Components
        add(VoltcraftItems.MOSFET_POWER_TRANSISTOR, "Power MOSFET Transistor");
        add(VoltcraftItems.SCHOTTKY_DIODE, "Schottky Barrier Diode");
        add(VoltcraftItems.LINEAR_REGULATOR, "Linear Voltage Regulator");
        add(VoltcraftItems.FILTER_CAPACITOR_ELECTROLYTIC, "Electrolytic Filter Capacitor");
        add(VoltcraftItems.COPPER_MAGNET_WIRE, "Enameled Copper Magnet Wire");
        add(VoltcraftItems.TRANSFORMER_CORE_LAMINATED, "Laminated Transformer Core");
        add(VoltcraftItems.BMS_LOGIC_BOARD, "Battery Management System (BMS) Board");

        // Portable Battery Cells (Item Form)
        add(VoltcraftItems.BATTERY_18650_LI_ION, "18650 Li-Ion Cell (3.7V 3000mAh)");
        add(VoltcraftItems.BATTERY_21700_HIGH_DRAIN, "21700 High-Drain Li-Ion Cell (3.7V 5000mAh)");
        add(VoltcraftItems.BATTERY_CELL_ALKALINE, "AA Alkaline Battery (1.5V 2000mAh)");
        add(VoltcraftItems.BATTERY_CELL_ALKALINE_AAA, "AAA Alkaline Battery (1.5V 1100mAh)");
        add(VoltcraftItems.BATTERY_CELL_ZINC_CARBON, "AA Zinc-Carbon Battery (1.5V 800mAh)");
        add(VoltcraftItems.BATTERY_COIN_CR2032, "CR2032 Lithium Coin Cell (3.0V 220mAh)");
        add(VoltcraftItems.BATTERY_CELL_LISOCL2, "Industrial Li-SOCl2 Backup Cell (3.6V 1500mAh)");
        add(VoltcraftItems.BATTERY_CELL_NICD, "AA NiCd Rechargeable Battery (1.2V 1200mAh)");
        add(VoltcraftItems.BATTERY_CELL_NIMH, "AA NiMH Rechargeable Battery (1.2V 2500mAh)");
        add(VoltcraftItems.BATTERY_CELL_NIMH_AAA, "AAA NiMH Rechargeable Battery (1.2V 900mAh)");
    }

    private void registerBlock(String name, String translation) {
        add("block.voltcraft." + name, translation);
    }
}
