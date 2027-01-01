package com.ostapyrih.voltcraft.datagen;

import com.ostapyrih.voltcraft.simulation.electrical.PanelModule;
import com.ostapyrih.voltcraft.item.PanelModuleItem;
import com.ostapyrih.voltcraft.block.wiring.WallGlandBlock;
import com.ostapyrih.voltcraft.block.wiring.WireBoxBlock;
import com.ostapyrih.voltcraft.block.wiring.TimerSwitchBlock;
import com.ostapyrih.voltcraft.block.wiring.ModularPanelBlock;
import com.ostapyrih.voltcraft.block.wiring.MeterSocketBlock;
import com.ostapyrih.voltcraft.block.wiring.DimmerBlock;
import com.ostapyrih.voltcraft.block.wiring.ChangeoverSwitchBlock;
import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.block.generation.FoldingPanelBlock;
import com.ostapyrih.voltcraft.block.portable.PortablePower;
import com.ostapyrih.voltcraft.block.portable.PortablePowerBlock;
import com.ostapyrih.voltcraft.block.storage.BatteryBenchBlock;
import com.ostapyrih.voltcraft.block.switchgear.CopperBusbarBlock;
import com.ostapyrih.voltcraft.block.wiring.GroundRodBlock;
import net.neoforged.neoforge.client.model.generators.BlockModelBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import com.ostapyrih.voltcraft.item.WireItem;
import com.ostapyrih.voltcraft.block.wiring.DcTerminalBlock;
import com.ostapyrih.voltcraft.block.wiring.OutletBlock;
import com.ostapyrih.voltcraft.block.wiring.FixtureBlock;
import com.ostapyrih.voltcraft.block.wiring.LightSwitchBlock;
import com.ostapyrih.voltcraft.block.wiring.EnergyMeterBlock;
import com.ostapyrih.voltcraft.block.wiring.PanelBlock;
import com.ostapyrih.voltcraft.block.wiring.WiringBlock;
import com.ostapyrih.voltcraft.block.generation.ThreePhaseGeneratorBlock;
import com.ostapyrih.voltcraft.block.storage.BatteryChargerBlock;
import com.ostapyrih.voltcraft.block.switchgear.CircuitBreakerBlock;
import com.ostapyrih.voltcraft.block.switchgear.ContactorRelayBlock;
import com.ostapyrih.voltcraft.block.switchgear.FuseBoxBlock;
import com.ostapyrih.voltcraft.block.switchgear.KnifeSwitchBlock;
import net.minecraft.world.level.block.state.BlockState;
import java.util.Locale;
import java.util.function.Function;
import com.ostapyrih.voltcraft.Voltcraft;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.cable.InsulatedCableBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeGeneratorBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeLoadBlock;
import com.ostapyrih.voltcraft.block.generation.HandCrankGeneratorBlock;
import com.ostapyrih.voltcraft.block.generation.PortableGeneratorBlock;
import com.ostapyrih.voltcraft.block.generation.SolarPanelBlock;
import com.ostapyrih.voltcraft.block.storage.BatteryBlock;
import com.ostapyrih.voltcraft.block.storage.BatteryRackBlock;
import com.ostapyrih.voltcraft.item.VoltcraftItems;
import net.minecraft.core.Direction;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.client.model.generators.MultiPartBlockStateBuilder;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

/** Generates blockstates, block models and item models from the voltcraft textures. */
public class VoltcraftModelGenerator extends BlockStateProvider {

    private final DeviceModels devices = new DeviceModels(this);

    public VoltcraftModelGenerator(PackOutput output, ExistingFileHelper existingFiles) {
        super(output, Voltcraft.MOD_ID, existingFiles);
    }

    @Override
    protected void registerStatesAndModels() {
        VoltcraftBlocks.ALL_BLOCKS.forEach((id, block) -> registerBlock(id.getPath(), block));
        VoltcraftItems.ALL_ITEMS.values().forEach(item -> {
            if (item instanceof WireItem wire && !wire.isCable()) {
                // The coil takes the colour of the insulation, the bare ends show the metal.
                String name = BuiltInRegistries.ITEM.getKey(item).getPath();
                itemModels().withExistingParent(name, "item/generated").texture("layer0", modLoc("item/wire_coil"))
                    .texture("layer1", modLoc("item/" + name));
            } else if (item instanceof PanelModuleItem module) {
                ModelFile on = panelModule(module.module(), true);
                panelModule(module.module(), false);
                itemModels().withExistingParent(BuiltInRegistries.ITEM.getKey(item).getPath(), on.getLocation()).transforms()
                    .transform(ItemDisplayContext.GUI).rotation(20, 205, 0).scale(2.6F).end()
                    .transform(ItemDisplayContext.GROUND).translation(0, 3, 0).scale(1.2F).end()
                    .transform(ItemDisplayContext.FIXED).rotation(0, 0, 0).scale(2.4F).end()
                    .transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND).rotation(75, 45, 0).translation(0, 2.5F, 0).scale(1.0F).end()
                    .transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND).rotation(0, 200, 0).translation(0, 3, 0).scale(1.2F).end();
            } else if (!(item instanceof BlockItem)) {
                itemModels().basicItem(item);
            }
        });
    }

    private void registerBlock(String name, Block block) {
        if (block instanceof WiringBlock) {
            // Drawn by the client from the wires it holds.
            simpleBlock(block, models().getBuilder(name).texture("particle", modLoc("block/wire")));
        } else if (block instanceof GroundRodBlock) {
            simpleBlockWithItem(block, models().withExistingParent(name, mcLoc("block/block")).texture("rod", modLoc("block/" + name))
                .texture("particle", modLoc("block/" + name))
                .element().from(7, 0, 7).to(9, 7, 9).allFaces((side, face) -> face.texture("#rod")).end()
                .element().from(6, 0, 6).to(10, 2, 10).allFaces((side, face) -> face.texture("#rod")).end());
        } else if (block instanceof EnergyMeterBlock) {
            ModelFile meter = plate(name, name, 10, 14, EnergyMeterBlock.DEPTH);
            getVariantBuilder(block).forAllStates(state -> onWall(meter, state.getValue(FixtureBlock.FACING)));
            simpleBlockItem(block, meter);
        } else if (block instanceof ModularPanelBlock modular) {
            ModelFile box = modularPanel(name, modular);
            getVariantBuilder(block).forAllStates(state -> onWall(box, state.getValue(FixtureBlock.FACING)));
            simpleBlockItem(block, box);
        } else if (block instanceof DimmerBlock) {
            dimmer(name, block);
        } else if (block instanceof TimerSwitchBlock) {
            ModelFile off = timer(name, false);
            ModelFile on = timer(name + "_on", true);
            getVariantBuilder(block).forAllStates(state -> onWall(state.getValue(TimerSwitchBlock.ON) ? on : off, state.getValue(FixtureBlock.FACING)));
            simpleBlockItem(block, off);
        } else if (block instanceof ChangeoverSwitchBlock) {
            ModelFile off = changeover(name, block, false);
            ModelFile on = changeover(name + "_on", block, true);
            getVariantBuilder(block).forAllStates(state -> onWall(state.getValue(ChangeoverSwitchBlock.ON) ? on : off, state.getValue(FixtureBlock.FACING)));
            simpleBlockItem(block, off);
        } else if (block instanceof PanelBlock) {
            panel(name, block);
        } else if (block instanceof LightSwitchBlock) {
            ModelFile off = rocker(name, false);
            ModelFile on = rocker(name + "_on", true);
            getVariantBuilder(block).forAllStates(state -> onWall(state.getValue(LightSwitchBlock.ON) ? on : off,
                state.getValue(FixtureBlock.FACING)));
            simpleBlockItem(block, off);
        } else if (block instanceof FixtureBlock) {
            ModelFile model = block instanceof OutletBlock outlet ? outlet(name, outlet)
                : block instanceof DcTerminalBlock ? dcTerminal(name) : fixtureBox(name, (FixtureBlock) block);
            getVariantBuilder(block).forAllStates(state -> onWall(model, state.getValue(FixtureBlock.FACING)));
            simpleBlockItem(block, model);
        } else if (devices.has(block)) {
            horizontal(block, devices.model(name, block));
        } else if (block instanceof BatteryBenchBlock) {
            horizontal(block, bench(name));
        } else if (block instanceof BatteryChargerBlock) {
            horizontal(block, chargerTray(name));
        } else if (block instanceof PortablePowerBlock power) {
            boolean station = power.model().isStation();
            portable(block, station ? powerStation(name, power.model()) : powerBank(name, power.model()), station ? 0.72F : 1.9F, station ? 5.0F : 0.6F);
        } else if (block instanceof FoldingPanelBlock panel) {
            portable(block, foldingPanel(name, panel), (float) (7.5 / panel.halfLength()), 0.4F);
        } else if (block instanceof PortableGeneratorBlock || block instanceof ThreePhaseGeneratorBlock) {
            ModelFile stopped = block instanceof PortableGeneratorBlock ? portableGenerator(name) : threePhaseGenerator(name);
            ModelFile running = models().withExistingParent(name + "_running", modLoc("block/" + name))
                .texture("lamp", modLoc("block/generator_lamp_on"));
            horizontal(block, state -> state.getValue(PortableGeneratorBlock.RUNNING) ? running : stopped);
            simpleBlockItem(block, stopped);
        } else if (block instanceof KnifeSwitchBlock) {
            ModelFile closed = devices.knifeSwitch(name, false);
            ModelFile open = devices.knifeSwitch(name + "_open", true);
            horizontal(block, state -> state.getValue(KnifeSwitchBlock.OPEN) ? open : closed);
            simpleBlockItem(block, closed);
        } else if (block instanceof ContactorRelayBlock) {
            ModelFile open = devices.contactor(name, false);
            ModelFile closed = devices.contactor(name + "_closed", true);
            getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder().modelFile(state.getValue(ContactorRelayBlock.CLOSED) ? closed : open).build());
            simpleBlockItem(block, open);
        } else if (block instanceof CopperBusbarBlock) {
            horizontal(block, devices.busbar(name));
        } else if (block instanceof CircuitBreakerBlock) {
            boolean residual = block == VoltcraftBlocks.RESIDUAL_CURRENT_BREAKER;
            ModelFile on = devices.breaker(name, residual, false);
            ModelFile tripped = devices.breaker(name + "_tripped", residual, true);
            horizontal(block, state -> state.getValue(CircuitBreakerBlock.TRIPPED) ? tripped : on);
            simpleBlockItem(block, on);
        } else if (block instanceof FuseBoxBlock) {
            ModelFile good = devices.fuse(name, true, false);
            ModelFile blown = devices.fuse(name + "_blown", true, true);
            ModelFile empty = devices.fuse(name + "_empty", false, false);
            horizontal(block, state -> !state.getValue(FuseBoxBlock.HAS_FUSE) ? empty : state.getValue(FuseBoxBlock.BLOWN) ? blown : good);
            simpleBlockItem(block, good);
        } else if (block instanceof HandCrankGeneratorBlock) {
            // The game turns the crank; only the item has it in its model.
            ModelFile body = handCrank(name, false);
            horizontal(block, state -> body);
            simpleBlockItem(block, handCrank(name + "_with_crank", true));
        } else if (block instanceof SolarPanelBlock) {
            ModelFile[] tilts = {solarPanel(name, name, 0), solarPanel(name, name + "_tilt_1", 1), solarPanel(name, name + "_tilt_2", 2)};
            horizontal(block, state -> tilts[state.getValue(SolarPanelBlock.TILT)]);
            simpleBlockItem(block, tilts[0]);
        } else if (block instanceof BatteryBlock battery) {
            horizontal(block, battery(name, battery));
        } else if (block instanceof BatteryRackBlock) {
            horizontal(block, rack(name));
        } else if (block instanceof CreativeGeneratorBlock || block instanceof CreativeLoadBlock) {
            horizontal(block, models().cubeBottomTop(name,
                texture(name, "_side"), texture(name, "_bottom"), texture(name, "_top")));
        } else if (block instanceof InsulatedCableBlock) {
            insulatedCable(name, block);
        } else {
            simpleBlockWithItem(block, cubeAll(block));
        }
    }

    /** A socket or switch is seen from low z; its wall is at z 16. */
    private BlockModelBuilder fixture(String name, String body) {
        return models().withExistingParent(name, mcLoc("block/block")).texture("body", modLoc("block/" + body))
            .texture("particle", modLoc("block/" + body)).renderType("minecraft:cutout");
    }

    static void solid(BlockModelBuilder model, String texture, double x1, double y1, double z1, double x2, double y2, double z2) {
        model.element().from((float) x1, (float) y1, (float) z1).to((float) x2, (float) y2, (float) z2)
            .allFaces((side, face) -> face.texture("#" + texture)).end();
    }

    /** Two steps instead of a rounded edge. */
    private static void frame(BlockModelBuilder model, double width, double height) {
        double x = 0.5 * width;
        double y = 0.5 * height;
        solid(model, "body", 8 - x, 8 - y, 15.3, 8 + x, 8 + y, 16);
        solid(model, "body", 8.3 - x, 8.3 - y, 14.9, 7.7 + x, 7.7 + y, 15.3);
    }

    /** A pipe of eight sides that sticks out of the wall, open in front. */
    static void pipe(BlockModelBuilder model, String texture, double x, double y, double inner, double wall, double front, double back) {
        double outer = inner + wall;
        double half = outer * Math.tan(Math.PI / 8.0);
        for (int turn = 0; turn < 2; turn++) {
            double[][] walls = {{x - half, y + inner, x + half, y + outer}, {x - half, y - outer, x + half, y - inner},
                {x + inner, y - half, x + outer, y + half}, {x - outer, y - half, x - inner, y + half}};
            for (double[] w : walls) {
                var element = model.element().from((float) w[0], (float) w[1], (float) front).to((float) w[2], (float) w[3], (float) back);
                if (turn == 1) {
                    element.rotation().origin((float) x, (float) y, 8.0F).axis(Direction.Axis.Z).angle(45.0F).end();
                }
                element.allFaces((side, face) -> face.texture("#" + texture)).end();
            }
        }
    }

    private ModelFile outlet(String name, OutletBlock block) {
        if (block.type().lines() == 3) {
            return threePhaseSocket(name, block);
        }
        if (block.supply() != null) {
            return usbSocket(name, block);
        }
        BlockModelBuilder model = fixture(name, block.isSealed() ? "cee_grey" : "fixture_white");
        if (block.isLead()) {
            solid(model, "body", 1, 5, 13.6, 15, 11, 16);
            solid(model, "body", 1.4, 5.4, 13, 14.6, 10.6, 13.6);
            for (int i = 0; i < block.outlets(); i++) {
                port(model, PlugType.SCHUKO, 8.0 - 16.0 * block.offset(i), 8.5, 13.0, false);
            }
            return model;
        }
        boolean isDouble = block.outlets() == 2;
        double cy = 8.0 + block.rise();
        double front = 16.0 - block.front();
        model.texture("groove", modLoc("block/fixture_groove")).texture("dark", modLoc("block/fixture_dark"));
        if (block.isSealed()) {
            // Deep box; the lid stands open above the plug.
            solid(model, "body", 3, 3, front + 0.95, 13, 13, 16);
            model.element().from(3.4F, 12.4F, (float) front - 6.6F).to(12.6F, 13.0F, (float) front + 0.95F)
                .rotation().origin(8, 13, (float) front + 0.95F).axis(Direction.Axis.X).angle(22.5F).end()
                .allFaces((side, face) -> face.texture("#body")).end();
        } else if (block instanceof MeterSocketBlock) {
            frame(model, 10, 14);
            double window = 8.0 + MeterSocketBlock.WINDOW;
            solid(model, "groove", 4.1, window - 1.7, 14.5, 11.9, window + 1.7, 14.9);
            solid(model, "dark", 4.4, window - 1.4, 14.3, 11.6, window + 1.4, 14.5);
        } else {
            frame(model, isDouble ? OutletBlock.DOUBLE_WIDTH : 10.0, 10.0);
        }
        double half = isDouble ? 3.45 : 3.7;
        double well = 16.0 * block.radius();
        // The hole in the picture has a radius of 5.65 of its 16 units.
        double shown = 8.0 * well / 5.65;
        double wide = isDouble ? 7.05 : 3.85;
        solid(model, "groove", 8 - wide, cy - 3.85, front + 0.85, 8 + wide, cy + 3.85, front + 0.95);
        model.texture("insert", modLoc("block/socket_insert")).texture("port", modLoc("block/port_schuko"));
        for (int i = 0; i < block.outlets(); i++) {
            double x = 8.0 - 16.0 * block.offset(i);
            // The front has a round hole in its picture; the pipe is the wall of the well behind it.
            solid(model, "body", x - half, cy + shown, front, x + half, cy + 3.7, front + 0.9);
            solid(model, "body", x - half, cy - 3.7, front, x + half, cy - shown, front + 0.9);
            solid(model, "body", x - half, cy - shown, front, x - shown, cy + shown, front + 0.9);
            solid(model, "body", x + shown, cy - shown, front, x + half, cy + shown, front + 0.9);
            model.element().from((float) (x - shown), (float) (cy - shown), (float) front).to((float) (x + shown), (float) (cy + shown), (float) front + 0.9F)
                .face(Direction.NORTH).uvs(0, 0, 16, 16).texture("#insert").end().end();
            pipe(model, "body", x, cy, well, 0.3, front + 0.02, front + 0.85);
            model.element().from((float) (x - well), (float) (cy - well), (float) front + 0.8F).to((float) (x + well), (float) (cy + well), (float) front + 0.85F)
                .face(Direction.NORTH).uvs(0, 0, 16, 16).texture("#port").end().end();
        }
        return model;
    }

    private ModelFile usbSocket(String name, OutletBlock block) {
        boolean dark = block.supply().isFedByDc();
        BlockModelBuilder model = fixture(name, dark ? "fixture_dark" : "fixture_white");
        frame(model, 10, 10);
        solid(model, "groove", 4.15, 4.15, 14.85, 11.85, 11.85, 14.95);
        solid(model, "body", 4.3, 4.3, 14, 11.7, 11.7, 14.9);
        model.texture("groove", modLoc("block/" + (dark ? "generator_dark" : "fixture_groove"))).texture("rim", modLoc("block/cee_grey")).texture("lamp", modLoc("block/generator_lamp_on"));
        for (int i = 0; i < block.outlets(); i++) {
            double x = 8.0 - 16.0 * block.offset(i);
            solid(model, "rim", x - 1.35, 7.2, 13.85, x + 1.35, 8.8, 14);
            picture(model, "port_usb", x, 8.0, 13.85, 1.2, 0.65, 0.02, false);
        }
        solid(model, "lamp", 7.75, 10.3, 13.9, 8.25, 10.8, 14);
        if (dark) {
            picture(model, "screw_plus", 10.0, 5.6, 14.0, 0.75, 0.75, 0.05, false);
            picture(model, "screw_minus", 6.0, 5.6, 14.0, 0.75, 0.75, 0.05, false);
        }
        return model;
    }

    /** A grey box with a red collar and its lid held open. */
    private ModelFile threePhaseSocket(String name, OutletBlock block) {
        BlockModelBuilder model = fixture(name, "cee_grey").texture("red", modLoc("block/cee_red"));
        double r = 16.0 * block.wellRadius();
        double box = 0.5 * OutletBlock.threePhaseWidth(block.type());
        solid(model, "body", 8 - box, 8 - box, 14.2, 8 + box, 8 + box, 16);
        solid(model, "body", 8.4 - box, 8.4 - box, 13.6, 7.6 + box, 7.6 + box, 14.2);
        pipe(model, "red", 8, 8, r, 0.7, 12.0, 13.6);
        // Up into the corners of the collar, which is not quite round.
        picture(model, "port_cee_16", 8, 8, 13.4, 1.082 * r, 1.082 * r, 0.05, false);
        double top = 8.7 + r;
        solid(model, "body", 7, top, 13.0, 9, top + 0.7, 14.2);
        model.element().from((float) (8.7 - r), (float) top, 7.5F).to((float) (7.3 + r), (float) top + 0.6F, 13.0F)
            .rotation().origin(8, (float) top, 13).axis(Direction.Axis.X).angle(22.5F).end()
            .allFaces((side, face) -> face.texture("#red")).end();
        return model;
    }

    private ModelFile dcTerminal(String name) {
        double front = 16.0 - DcTerminalBlock.DEPTH;
        BlockModelBuilder model = fixture(name, "fixture_dark").texture("rim", modLoc("block/cee_grey"));
        solid(model, "body", 3, 3, front + 0.6, 13, 13, 16);
        solid(model, "body", 3.4, 3.4, front, 12.6, 12.6, front + 0.6);
        picture(model, "port_dc_12", 8, 8, front, 1.3, 1.3, 0.05, false);
        picture(model, "screw_plus", 10.8, 5.2, front, 1.1, 1.1, 0.05, false);
        picture(model, "screw_minus", 5.2, 5.2, front, 1.1, 1.1, 0.05, false);
        return model;
    }

    /** The key leans in or out in small steps. */
    private ModelFile fixtureBox(String name, FixtureBlock block) {
        if (!(block instanceof WireBoxBlock) || block instanceof WallGlandBlock || !block.isSealed()) {
            return plate(name, name, 10, 10, 4);
        }
        // Grey box with a screwed lid and a rubber gland on each side.
        BlockModelBuilder model = fixture(name, "cee_grey").texture("rubber", modLoc("block/fixture_dark"));
        solid(model, "body", 3.6, 3.6, 13, 12.4, 12.4, 16);
        solid(model, "body", 3.4, 3.4, 12.2, 12.6, 12.6, 13);
        for (double x : new double[]{4.2, 11.0}) {
            for (double y : new double[]{4.2, 11.0}) {
                solid(model, "rubber", x, y, 12.1, x + 0.8, y + 0.8, 12.2);
            }
        }
        solid(model, "rubber", 3.0, 7, 13.6, 3.6, 9, 15.6);
        solid(model, "rubber", 12.4, 7, 13.6, 13.0, 9, 15.6);
        solid(model, "rubber", 7, 3.0, 13.6, 9, 3.6, 15.6);
        solid(model, "rubber", 7, 12.4, 13.6, 9, 13.0, 15.6);
        return model;
    }

    /** Open box with a rail behind each of two windows. Devices are drawn by the client. */
    private ModelFile modularPanel(String name, ModularPanelBlock block) {
        BlockModelBuilder model = fixture(name, "fixture_white").texture("groove", modLoc("block/fixture_groove"))
            .texture("rail", modLoc("block/fixture_side")).texture("dark", modLoc("block/fixture_dark"));
        double half = ModularPanelBlock.width(block.places()) / 2.0;
        double inner = block.columns() * ModularPanelBlock.PITCH / 2.0 + 0.1;
        solid(model, "groove", 8 - half + 0.2, 1.2, 14.95, 7.8 + half, 14.8, 16);
        solid(model, "body", 8 - half, 1, 12.6, 8 - inner, 15, 16);
        solid(model, "body", 8 + inner, 1, 12.6, 8 + half, 15, 16);
        solid(model, "body", 8 - inner, 1, 12.6, 8 + inner, 2.2, 16);
        solid(model, "body", 8 - inner, 7.4, 12.6, 8 + inner, 8.6, 16);
        solid(model, "body", 8 - inner, 13.8, 12.6, 8 + inner, 15, 16);
        for (double y : new double[]{8 - ModularPanelBlock.RAIL, 8 + ModularPanelBlock.RAIL}) {
            solid(model, "rail", 8 - inner, y - 0.9, 14.5, 8 + inner, y + 0.9, 14.95);
        }
        int share = block.columns() / ModularPanelBlock.GROUPS;
        for (int group = 0; group < ModularPanelBlock.GROUPS; group++) {
            // A dash under each group shows which places belong together.
            double from = 8 + block.columns() - 2.0 * share * group;
            solid(model, "dark", from - 2.0 * share + 0.3, 1.5, 12.5, from - 0.3, 1.8, 12.6);
        }
        solid(model, "dark", 8.3 - block.columns(), 14.2, 12.5, 7.7 + block.columns(), 14.5, 12.6);
        return model;
    }

    /** 18 mm wide, around the middle of the block. The picture holds the whole front, six texels to a pixel. */
    private ModelFile panelModule(PanelModule module, boolean on) {
        String name = "panel_module_" + module.getSerializedName();
        BlockModelBuilder model = fixture(name + (on ? "" : "_off"), "fixture_white").texture("front", modLoc("block/" + name))
            .texture("dark", modLoc("block/fixture_dark"));
        double[][] steps = {{5.5, 6.3, 7.4, 9.4}, {6.3, 9.7, 6.6, 9.4}, {9.7, 10.5, 7.4, 9.4}};
        for (double[] step : steps) {
            model.element().from(7.05F, (float) step[0], (float) step[2]).to(8.95F, (float) step[1], (float) step[3]).allFaces((side, face) -> {
                if (side == Direction.NORTH) {
                    face.uvs(0, (float) (3 * (10.5 - step[1])), 6, (float) (3 * (10.5 - step[0]))).texture("#front");
                } else {
                    face.texture("#body");
                }
            }).end();
        }
        if (module != PanelModule.VOLTAGE_RELAY) {
            double y = on ? 7.65 : 6.75;
            solid(model, "dark", 7.45, y, 5.8, 8.55, y + 0.65, 6.7);
        }
        return model;
    }

    /** A dash below the rocker for a two-way switch, two for a crossover. */
    private ModelFile changeover(String name, Block block, boolean on) {
        BlockModelBuilder model = (BlockModelBuilder) rocker(name, on);
        if (block == VoltcraftBlocks.SWITCH_TWO_WAY) {
            solid(model, "groove", 7.2, 3.7, 14.8, 8.8, 4.0, 14.9);
        } else {
            solid(model, "groove", 6.0, 3.7, 14.8, 7.6, 4.0, 14.9);
            solid(model, "groove", 8.4, 3.7, 14.8, 10.0, 4.0, 14.9);
        }
        return model;
    }

    /** A key above and below for the brightness, a big one between them, and a column of light that tells the level. */
    private void dimmer(String name, Block block) {
        BlockModelBuilder model = fixture(name, "fixture_white").texture("groove", modLoc("block/fixture_groove"))
            .texture("dark", modLoc("block/fixture_dark"));
        frame(model, 10, 10);
        solid(model, "groove", 4.4, 4.4, 14.5, 11.6, 11.6, 14.9);
        solid(model, "body", 5.9, 9.55, 13.9, 11.3, 11.3, 14.5);
        solid(model, "body", 5.9, 6.65, 13.7, 11.3, 9.35, 14.5);
        solid(model, "body", 5.9, 4.7, 13.9, 11.3, 6.45, 14.5);
        solid(model, "dark", 7.9, 10.25, 13.85, 9.3, 10.5, 13.9);
        solid(model, "dark", 8.47, 9.7, 13.85, 8.73, 11.05, 13.9);
        solid(model, "dark", 7.9, 5.45, 13.85, 9.3, 5.7, 13.9);
        solid(model, "dark", 4.8, 4.7, 14.4, 5.6, 11.3, 14.5);
        MultiPartBlockStateBuilder parts = getMultipartBuilder(block);
        for (Direction facing : Direction.values()) {
            parts.part().modelFile(model).rotationX(tilt(facing)).rotationY(turn(facing)).addModel().condition(FixtureBlock.FACING, facing);
        }
        for (int level : DimmerBlock.LEVEL.getPossibleValues()) {
            BlockModelBuilder light = fixture(name + "_level_" + level, "generator_lamp_on");
            solid(light, "body", 4.9, 4.8, 14.3, 5.5, 4.8 + 0.64 * level, 14.4);
            for (Direction facing : Direction.values()) {
                parts.part().modelFile(light).rotationX(tilt(facing)).rotationY(turn(facing)).addModel()
                    .condition(FixtureBlock.FACING, facing).condition(DimmerBlock.LEVEL, level).condition(DimmerBlock.ON, true);
            }
        }
        simpleBlockItem(block, model);
    }

    /** A window for the time, the key under it and a lamp. */
    private ModelFile timer(String name, boolean on) {
        BlockModelBuilder model = fixture(name, "fixture_white").texture("groove", modLoc("block/fixture_groove"))
            .texture("dark", modLoc("block/fixture_dark")).texture("lamp", modLoc("block/" + (on ? "generator_lamp_on" : "fixture_groove")));
        frame(model, 10, 10);
        solid(model, "body", 4.4, 4.4, 14.4, 11.6, 11.6, 14.9);
        solid(model, "dark", 4.9, 8.2, 14.3, 11.1, 11.2, 14.4);
        solid(model, "groove", 5.2, 4.8, 14.3, 10.8, 6.9, 14.4);
        solid(model, "body", 5.4, 5.0, on ? 14.1 : 13.8, 10.6, 6.7, 14.3);
        solid(model, "lamp", 7.6, 7.3, 14.3, 8.4, 7.8, 14.4);
        return model;
    }

    private ModelFile rocker(String name, boolean on) {
        BlockModelBuilder model = fixture(name, "fixture_white");
        model.texture("groove", modLoc("block/fixture_groove")).texture("pressed", modLoc("block/fixture_white_pressed"));
        frame(model, 10, 10);
        solid(model, "groove", 4.4, 4.4, 14.5, 11.6, 11.6, 14.9);
        int steps = 14;
        for (int i = 0; i < steps; i++) {
            double low = 4.7 + 6.6 * i / steps;
            double out = 1.0 * (on ? i + 0.5 : steps - i - 0.5) / steps;
            solid(model, (i < steps / 2) == on ? "pressed" : "body", 4.7, low, 14.3 - out, 11.3, low + 6.6 / steps, 14.5);
        }
        return model;
    }

    /** A plate in the middle of the wall behind a block that faces north. Its front is cut out of the texture in place. */
    private BlockModelBuilder plate(String name, String front, int width, int height, int depth) {
        float x = (16 - width) / 2.0F;
        float y = (16 - height) / 2.0F;
        return models().withExistingParent(name, mcLoc("block/block"))
            .texture("front", modLoc("block/" + front)).texture("side", modLoc("block/fixture_side"))
            .texture("particle", modLoc("block/fixture_side"))
            .element().from(x, y, 16 - depth).to(16 - x, 16 - y, 16)
            .allFaces((side, face) -> face.texture(side == Direction.NORTH ? "#front" : "#side")).end();
    }

    /** Low tray, open above, with a strip of lamps in front and the USB port behind. Cells and lamps are drawn by the client. */
    private ModelFile chargerTray(String name) {
        BlockModelBuilder model = models().withExistingParent(name, mcLoc("block/block"))
            .texture("top", texture(name, "_top")).texture("side", texture(name, "_side")).texture("particle", texture(name, "_side"));
        float[][] boxes = {{2, 0, 3.5F, 14, 1, 12.5F}, {2, 1, 3.5F, 14, 2.2F, 5.2F}, {2, 1, 11.3F, 14, 2.5F, 12.5F},
            {2, 1, 5.2F, 2.6F, 2.2F, 11.3F}, {13.4F, 1, 5.2F, 14, 2.2F, 11.3F},
            {5.1F, 1, 5.2F, 5.5F, 1.9F, 11.3F}, {7.8F, 1, 5.2F, 8.2F, 1.9F, 11.3F}, {10.5F, 1, 5.2F, 10.9F, 1.9F, 11.3F},
            {6.5F, 2.5F, 11.1F, 9.5F, 3.1F, 12.7F}};
        for (float[] b : boxes) {
            model.element().from(b[0], b[1], b[2]).to(b[3], b[4], b[5])
                .allFaces((side, face) -> face.texture(side == Direction.UP ? "#top" : "#side")).end();
        }
        // The USB port is on top, behind the cells.
        model.texture("port", modLoc("block/port_usb")).renderType("minecraft:cutout");
        model.element().from(7.0F, 3.1F, 11.4F).to(9.0F, 3.14F, 12.4F).face(Direction.UP).uvs(0, 4, 16, 12).texture("#port").end().end();
        return model;
    }

    /** A low thing on the ground. In the inventory it is drawn larger, and in the middle. */
    private void portable(Block block, ModelFile model, float size, float middle) {
        horizontal(block, state -> model);
        float down = 8.0F - middle;
        itemModels().withExistingParent(BuiltInRegistries.BLOCK.getKey(block).getPath(), model.getLocation()).transforms()
            .transform(ItemDisplayContext.GUI).rotation(30, 225, 0).translation(0, 0.87F * down * size, 0).scale(size).end()
            .transform(ItemDisplayContext.GROUND).translation(0, 3 + 0.5F * down * size, 0).scale(0.5F * size).end()
            .transform(ItemDisplayContext.FIXED).rotation(90, 0, 0).translation(0, 0, down * size).scale(size).end()
            .transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND).rotation(75, 45, 0).translation(0, 2.5F, 0.4F * down * size).scale(0.4F * size).end()
            .transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND).rotation(0, 45, 0).translation(0, 0.4F * down * size, 0).scale(0.45F * size).end();
    }

    private BlockModelBuilder boxes(String name, String side, String top) {
        return models().withExistingParent(name, mcLoc("block/block")).texture("side", modLoc("block/" + side))
            .texture("top", modLoc("block/" + top)).texture("particle", modLoc("block/" + side));
    }

    private static void box(BlockModelBuilder model, double x1, double y1, double z1, double x2, double y2, double z2) {
        model.element().from((float) x1, (float) y1, (float) z1).to((float) x2, (float) y2, (float) z2)
            .allFaces((side, face) -> face.texture(side == Direction.UP ? "#top" : "#side")).end();
    }

    /** Opening of a port on the front ({@code z} of the case), or on the back. */
    void port(BlockModelBuilder model, PlugType type, double x, double y, double z, boolean behind) {
        double halfWidth = switch (type) {
            case SCHUKO -> 1.4;
            case USB_C -> 0.35;
            case USB -> 0.5;
            default -> 0.6;
        };
        double halfHeight = type == PlugType.USB ? 0.25 : type == PlugType.USB_C ? 0.15 : type == PlugType.SOLAR ? 0.35 : halfWidth;
        picture(model, "port_" + type.name().toLowerCase(Locale.ROOT), x, y, z, halfWidth, halfHeight, 0.04, behind);
    }

    /** A thin plate on the front or back of a case that shows the whole texture. */
    void picture(BlockModelBuilder model, String picture, double x, double y, double z, double halfWidth, double halfHeight,
                         double depth, boolean behind) {
        model.texture(picture, modLoc("block/" + picture)).renderType("minecraft:cutout");
        model.element().from((float) (x - halfWidth), (float) (y - halfHeight), (float) (behind ? z : z - depth))
            .to((float) (x + halfWidth), (float) (y + halfHeight), (float) (behind ? z + depth : z))
            .face(behind ? Direction.SOUTH : Direction.NORTH).uvs(0, 0, 16, 16).texture("#" + picture).end().end();
    }

    private void ports(BlockModelBuilder model, PortablePower power) {
        power.ports().forEach(port -> port(model, port.type(), port.x(), port.y(), port.isBehind() ? power.to()[2] : power.from()[2], port.isBehind()));
    }

    private ModelFile powerBank(String name, PortablePower power) {
        BlockModelBuilder model = boxes(name, "power_bank_side", "power_bank_top");
        double[] a = power.from();
        double[] b = power.to();
        box(model, a[0], a[1], a[2], b[0], b[1], b[2]);
        ports(model, power);
        port(model, PlugType.USB_C, 8.0, 0.5 * b[1], b[2], true);
        return model;
    }

    /** Case with a display, sockets in front, inlets behind, vents at the sides, and something to carry it by. */
    private ModelFile powerStation(String name, PortablePower power) {
        BlockModelBuilder model = boxes(name, "power_station_side", "power_station_top").texture("vent", modLoc("block/power_station_vent"))
            .texture("trim", modLoc("block/power_station_trim"));
        double[] a = power.from();
        double[] b = power.to();
        double foot = 0.6;
        model.element().from((float) a[0], (float) foot, (float) a[2]).to((float) b[0], (float) b[1], (float) b[2])
            .allFaces((side, face) -> face.texture(side.getAxis() == Direction.Axis.X ? "#vent" : side == Direction.UP ? "#top" : "#side")).end();
        if (power.isHeavy()) {
            for (double x : new double[]{a[0] - 0.5, b[0] - 0.7}) {
                trim(model, x, 0.0, b[2] - 3.2, x + 1.2, 2.8, b[2] - 0.4);
            }
            trim(model, a[0] + 0.6, 0.0, a[2] + 0.4, b[0] - 0.6, foot, a[2] + 1.6);
            // The pulled-out handle.
            for (double x : new double[]{4.4, 11.0}) {
                trim(model, x, b[1], b[2] - 0.8, x + 0.6, 15.4, b[2] - 0.2);
            }
            trim(model, 4.4, 15.4, b[2] - 1.0, 11.6, 16.0, b[2]);
        } else {
            for (double x : new double[]{a[0] + 0.6, b[0] - 2.0}) {
                trim(model, x, 0.0, a[2] + 0.4, x + 1.4, foot, b[2] - 0.4);
            }
            boolean single = power.wattHours() < 500.0;
            double top = b[1] + 1.7;
            for (double x : single ? new double[]{a[0] + 0.8, b[0] - 1.6} : new double[]{a[0], b[0] - 0.8}) {
                if (single) {
                    trim(model, x, b[1], 7.6, x + 0.8, top, 8.4);
                } else {
                    trim(model, x, b[1], a[2] + 1.0, x + 0.8, top, a[2] + 1.8);
                    trim(model, x, b[1], b[2] - 1.8, x + 0.8, top, b[2] - 1.0);
                    trim(model, x, top - 0.7, a[2] + 1.8, x + 0.8, top, b[2] - 1.8);
                }
            }
            if (single) {
                trim(model, a[0] + 1.6, top - 0.8, 7.6, b[0] - 1.6, top, 8.4);
            }
        }
        double wide = power.wattHours() < 500.0 ? 2.5 : 3.0;
        picture(model, "power_station_screen", b[0] - 0.6 - wide, b[1] - 2.35, a[2], wide, 1.25, 0.02, false);
        picture(model, "port_inlet", 11.0, 3.0, b[2], 0.9, 0.7, 0.04, true);
        ports(model, power);
        return model;
    }

    private static void trim(BlockModelBuilder model, double x1, double y1, double z1, double x2, double y2, double z2) {
        model.element().from((float) x1, (float) y1, (float) z1).to((float) x2, (float) y2, (float) z2)
            .allFaces((side, face) -> face.texture("#trim")).end();
    }

    /** Leaves of cloth with cells, and a pocket with the ports in front. */
    private ModelFile foldingPanel(String name, FoldingPanelBlock panel) {
        BlockModelBuilder model = boxes(name, "solar_panel_folding_cloth", "solar_panel_folding_cells");
        double w = panel.halfWidth();
        double l = panel.halfLength();
        double pocket = 1.8;
        int leaves = panel.watts() == 25 ? 2 : panel.watts() == 50 ? 3 : 4;
        double length = (2.0 * l - pocket) / leaves;
        for (int i = 0; i < leaves; i++) {
            double from = 8.0 - l + pocket + i * length;
            model.element().from((float) (8.0 - w), 0, (float) from).to((float) (8.0 + w), (float) FoldingPanelBlock.LEAF, (float) (from + length - 0.25))
                .allFaces((side, face) -> face.texture(side == Direction.UP ? "#top" : "#side").uvs(0, 0, 16, side.getAxis().isVertical() ? 16 : 1)).end();
        }
        // The seams that hold the leaves together.
        model.element().from((float) (8.0 - w + 0.5), 0, (float) (8.0 - l + pocket)).to((float) (8.0 + w - 0.5), 0.3F, (float) (8.0 + l - 0.3))
            .allFaces((side, face) -> face.texture("#side")).end();
        model.element().from((float) (8.0 - w), 0, (float) (8.0 - l)).to((float) (8.0 + w), (float) FoldingPanelBlock.POCKET, (float) (8.0 - l + pocket))
            .allFaces((side, face) -> face.texture("#side")).end();
        for (int i = 0; i < 2; i++) {
            port(model, PlugType.USB, 8.0 + w - 1.2 - 1.6 * i, FoldingPanelBlock.POCKET / 2.0, 8.0 - l, false);
        }
        if (panel.hasLead()) {
            port(model, PlugType.SOLAR, 8.0 - w + 1.2, FoldingPanelBlock.POCKET / 2.0, 8.0 - l, false);
        }
        return model;
    }

    private static ConfiguredModel[] onWall(ModelFile model, Direction facing) {
        return ConfiguredModel.builder().modelFile(model).rotationX(tilt(facing)).rotationY(turn(facing)).build();
    }

    private static int tilt(Direction side) {
        return side == Direction.UP ? 270 : side == Direction.DOWN ? 90 : 0;
    }

    private static int turn(Direction side) {
        return side.getAxis().isVertical() ? 0 : ((int) side.toYRot() + 180) % 360;
    }

    /** The box, and a lever for each breaker: up while it is on. */
    private void panel(String name, Block block) {
        ModelFile box = plate(name, name, 14, 14, 4);
        MultiPartBlockStateBuilder parts = getMultipartBuilder(block);
        for (Direction facing : Direction.values()) {
            parts.part().modelFile(box).rotationX(tilt(facing)).rotationY(turn(facing)).addModel()
                .condition(FixtureBlock.FACING, facing);
        }
        for (int i = 0; i < PanelBlock.BREAKERS.size(); i++) {
            // Seen from the front, x runs from right to left.
            float x = i == 0 ? 8.0F : 12.5F - 4.5F * (i - 1);
            for (boolean on : new boolean[]{true, false}) {
                float y = (i == 0 ? 10.0F : 3.0F) + (on ? 2.0F : 0.0F);
                ModelFile lever = models().withExistingParent(name + "_lever_" + i + (on ? "_on" : "_off"), mcLoc("block/block"))
                    .texture("lever", modLoc("block/panel_lever" + (on ? "_on" : "_off"))).texture("particle", modLoc("block/fixture_side"))
                    .element().from(x - 1, y, 11).to(x + 1, y + 2, 12).allFaces((side, face) -> face.texture("#lever")).end();
                for (Direction facing : Direction.values()) {
                    parts.part().modelFile(lever).rotationX(tilt(facing)).rotationY(turn(facing)).addModel()
                        .condition(FixtureBlock.FACING, facing).condition(PanelBlock.BREAKERS.get(i), on);
                }
            }
        }
        simpleBlockItem(block, box);
    }

    /** Bare metal on the two ends, insulation on the other faces: one quad per face, picked by the state. */
    private void insulatedCable(String name, Block block) {
        ModelFile insulation = face(name + "_insulation", modLoc("block/" + name));
        ModelFile end = face(name + "_end", texture(name, "_end"));
        MultiPartBlockStateBuilder parts = getMultipartBuilder(block);
        for (Direction side : Direction.values()) {
            int x = side == Direction.UP ? 270 : side == Direction.DOWN ? 90 : 0;
            int y = side.getAxis().isVertical() ? 0 : ((int) side.toYRot() + 180) % 360;
            parts.part().modelFile(end).rotationX(x).rotationY(y).addModel()
                .condition(InsulatedCableBlock.property(side), true);
            parts.part().modelFile(insulation).rotationX(x).rotationY(y).addModel()
                .condition(InsulatedCableBlock.property(side), false);
        }
        simpleBlockItem(block, models().cubeColumnHorizontal(name, modLoc("block/" + name), texture(name, "_end")));
    }

    private ModelFile face(String name, ResourceLocation texture) {
        return models().withExistingParent(name, mcLoc("block/block"))
            .texture("face", texture).texture("particle", texture)
            .element().from(0, 0, 0).to(16, 16, 16)
            .face(Direction.NORTH).texture("#face").cullface(Direction.NORTH).end().end();
    }

    /** One model turned to the block's horizontal facing, with the model facing north. */
    /** A box with one texture; each face shows the part of it that lies at its place. */
    private static void part(BlockModelBuilder model, String texture, double x1, double y1, double z1, double x2, double y2, double z2) {
        model.element().from((float) x1, (float) y1, (float) z1).to((float) x2, (float) y2, (float) z2)
            .allFaces((side, face) -> face.texture("#" + texture)).end();
    }

    /** Strip with the screws, which are where they are on the back of the full block. */
    private void screwStrip(BlockModelBuilder model, String back, double x1, double x2, double z) {
        model.texture("screws", modLoc("block/" + back));
        model.element().from((float) x1, 2.0F, (float) z).to((float) x2, 6.0F, 16.0F)
            .allFaces((side, face) -> face.texture(side == Direction.SOUTH ? "#screws" : "#dark")).end();
    }

    private BlockModelBuilder engineSet(String name) {
        return models().withExistingParent(name, mcLoc("block/block")).texture("particle", modLoc("block/generator_shell"))
            .texture("shell", modLoc("block/generator_shell")).texture("dark", modLoc("block/generator_dark"))
            .texture("metal", modLoc("block/generator_metal")).texture("lamp", modLoc("block/generator_lamp_off"));
    }

    /** A case with a handle: sockets in front, pull cord at the right, exhaust at the left. */
    private BlockModelBuilder batteryBase(String name, String body) {
        return models().withExistingParent(name, mcLoc("block/block")).texture("body", modLoc("block/" + body)).texture("particle", modLoc("block/" + body))
            .texture("dark", modLoc("block/generator_dark")).texture("steel", modLoc("block/battery_steel")).texture("lead", modLoc("block/battery_post"));
    }

    /** Both posts with their straps to the edge of the block, where a thick cable meets them. Minus is in front. */
    private void posts(BlockModelBuilder model, double foot, double top) {
        for (int i = 0; i < 2; i++) {
            double z = i == 0 ? 3.0 : 13.0;
            double strap = foot + 0.45 * (top - foot);
            solid(model, "lead", 7.1, foot, z - 0.9, 8.9, top - 0.05, z + 0.9);
            solid(model, "lead", 7.3, strap - 0.4, i == 0 ? 0.0 : z + 0.9, 8.7, strap, i == 0 ? z - 0.9 : 16.0);
            solid(model, "lead", 7.3, strap - 3.4, i == 0 ? 0.0 : 15.7, 8.7, strap - 0.4, i == 0 ? 0.3 : 16.0);
            String screw = i == 0 ? "screw_minus" : "screw_plus";
            model.texture(screw, modLoc("block/" + screw)).renderType("minecraft:cutout");
            model.element().from(6.8F, (float) top - 0.05F, (float) z - 1.2F).to(9.2F, (float) top, (float) z + 1.2F)
                .face(Direction.UP).uvs(0, 0, 16, 16).texture("#" + screw).end().end();
        }
    }

    /** A picture on the left and right side of a case. */
    private void sidePictures(BlockModelBuilder model, String picture, double left, double right, double y, double z, double halfWidth, double halfHeight) {
        model.texture(picture, modLoc("block/" + picture));
        model.element().from((float) left - 0.04F, (float) (y - halfHeight), (float) (z - halfWidth)).to((float) right + 0.04F, (float) (y + halfHeight), (float) (z + halfWidth))
            .face(Direction.WEST).uvs(0, 0, 16, 16).texture("#" + picture).end()
            .face(Direction.EAST).uvs(0, 0, 16, 16).texture("#" + picture).end().end();
    }

    /** A picture on the front of a module, which is at high x. */
    private void frontPicture(BlockModelBuilder model, String picture, double y, double z, double halfWidth, double halfHeight) {
        model.texture(picture, modLoc("block/" + picture)).renderType("minecraft:cutout");
        model.element().from(15.5F, (float) (y - halfHeight), (float) (z - halfWidth)).to(15.54F, (float) (y + halfHeight), (float) (z + halfWidth))
            .face(Direction.EAST).uvs(0, 0, 16, 16).texture("#" + picture).end().end();
    }

    private ModelFile battery(String name, BatteryBlock block) {
        BlockModelBuilder model = batteryBase(name, name + "_case");
        switch (block.build()) {
            case CASE -> {
                model.texture("caps", modLoc("block/cee_grey"));
                solid(model, "body", 3.5, 0, 0.8, 12.5, 8.2, 15.2);
                solid(model, "body", 3.2, 8.2, 0.5, 12.8, 9.4, 15.5);
                for (int i = 0; i < 6; i++) {
                    double z = 8.0 + 1.25 * (i - 2.5);
                    solid(model, "caps", 7.5, 9.4, z - 0.45, 8.5, 9.8, z + 0.45);
                }
                // Grips at both ends.
                solid(model, "dark", 5.0, 5.6, 0.4, 11.0, 6.4, 0.8);
                solid(model, "dark", 5.0, 5.6, 15.2, 11.0, 6.4, 15.6);
                sidePictures(model, "battery_label", 3.5, 12.5, 4.3, 8.0, 4.4, 2.2);
            }
            case MODULE -> {
                // The front with the handles is at high x: plus is on its left, minus on its right.
                solid(model, "body", 0.5, 0.4, 1.5, 15.0, 8.5, 14.5);
                solid(model, "dark", 1.5, 0, 2.5, 14.0, 0.4, 13.5);
                solid(model, "body", 15.0, 0.2, 0.8, 15.5, 8.7, 15.2);
                for (double z : new double[]{1.8, 13.6}) {
                    solid(model, "steel", 15.7, 1.6, z, 16.0, 7.2, z + 0.6);
                    solid(model, "steel", 15.5, 1.6, z, 15.7, 2.2, z + 0.6);
                    solid(model, "steel", 15.5, 6.6, z, 15.7, 7.2, z + 0.6);
                }
                solid(model, "dark", 15.5, 6.4, 8.8, 15.6, 7.4, 12.8);
                frontPicture(model, "battery_label", 3.6, 10.8, 1.9, 0.95);
                frontPicture(model, "power_station_vent", 3.6, 5.0, 1.9, 1.9);
            }
            case TRAY -> {
                solid(model, "steel", 2, 0, 0.5, 14, 0.6, 15.5);
                solid(model, "steel", 2, 0.6, 0.5, 14, 3.2, 0.9);
                solid(model, "steel", 2, 0.6, 15.1, 14, 3.2, 15.5);
                solid(model, "steel", 2, 0.6, 0.9, 2.4, 3.2, 15.1);
                solid(model, "steel", 13.6, 0.6, 0.9, 14, 3.2, 15.1);
                for (int row = 0; row < 5; row++) {
                    double z = 1.0 + 2.82 * row;
                    for (double x : new double[]{2.6, 8.2}) {
                        solid(model, "body", x, 0.6, z, x + 5.2, 7.8, z + 2.62);
                        solid(model, "dark", x + (x < 8 ? 0.8 : 3.4), 7.8, z + 0.8, x + (x < 8 ? 1.8 : 4.4), 8.4, z + 1.8);
                    }
                    solid(model, "lead", 6.2, 7.8, z + 0.9, 9.8, 8.1, z + 1.7);
                }
            }
        }
        double foot = block.build() == BatteryBlock.Build.CASE ? 9.4 : block.build() == BatteryBlock.Build.MODULE ? 8.5 : 7.8;
        posts(model, foot, block.build().top());
        return model;
    }

    /** Holders for four by four cells, open above and at the sides; the cells are drawn by the client. */
    private ModelFile rack(String name) {
        BlockModelBuilder model = batteryBase(name, "generator_dark");
        solid(model, "body", 1.4, 0, 1.4, 14.6, 0.8, 14.6);
        for (double y : new double[]{0.8, 9.0}) {
            double top = y + 1.4;
            for (int i = 0; i <= 4; i++) {
                double at = 2.0 + 3.0 * i;
                double half = i % 4 == 0 ? 0.3 : 0.12;
                double middle = i == 0 ? 1.7 : i == 4 ? 14.3 : at;
                solid(model, "body", middle - half, y, 1.4, middle + half, top, 14.6);
                solid(model, "body", 1.4, y, middle - half, 14.6, top - 0.02, middle + half);
            }
        }
        for (double x : new double[]{1.4, 13.8}) {
            for (double z : new double[]{1.4, 13.8}) {
                solid(model, "steel", x, 0.8, z, x + 0.8, 11.2, z + 0.8);
            }
        }
        // Bridges that carry the posts over the cells.
        solid(model, "body", 6.9, 10.3, 1.4, 9.1, 11.2, 1.9);
        solid(model, "body", 6.9, 10.3, 14.1, 9.1, 11.2, 14.6);
        for (double z : new double[]{1.6, 11.6}) {
            solid(model, "body", 6.9, 11.2, z, 9.1, 11.5, z + 2.8);
        }
        posts(model, 11.5, 12.8);
        return model;
    }

    /** A table with a cabinet under it and a tester on top. */
    private ModelFile bench(String name) {
        BlockModelBuilder model = models().withExistingParent(name, mcLoc("block/block")).texture("particle", modLoc("block/battery_bench_wood"))
            .texture("top", texture(name, "_top")).texture("wood", modLoc("block/battery_bench_wood")).texture("steel", modLoc("block/battery_steel"))
            .texture("dark", modLoc("block/generator_dark")).texture("dial", modLoc("block/generator_dial"));
        model.element().from(0, 12.4F, 0).to(16, 13.6F, 16).allFaces((side, face) -> face.texture(side == Direction.UP ? "#top" : "#wood")).end();
        for (double z : new double[]{0.6, 14.2}) {
            solid(model, "steel", 14.2, 0, z, 15.4, 12.4, z + 1.2);
        }
        solid(model, "steel", 14.4, 2.0, 1.8, 15.2, 2.8, 14.2);
        solid(model, "steel", 0.6, 0.6, 1.0, 8.0, 12.4, 15.4);
        solid(model, "dark", 1.0, 0, 1.6, 7.6, 0.6, 14.8);
        for (double y : new double[]{1.0, 4.8, 8.6}) {
            solid(model, "wood", 1.0, y, 0.6, 7.6, y + 3.4, 1.0);
            solid(model, "dark", 3.2, y + 1.6, 0.3, 5.4, y + 2.0, 0.6);
        }
        solid(model, "dark", 8.6, 13.6, 9.0, 15.0, 16.0, 15.0);
        picture(model, "generator_dial", 11.8, 14.8, 9.0, 2.0, 1.0, 0.04, false);
        return model;
    }

    private ModelFile portableGenerator(String name) {
        BlockModelBuilder model = engineSet(name);
        for (double z : new double[]{3.0, 11.5}) {
            part(model, "dark", 4.0, 0.0, z, 12.0, 0.8, z + 1.5);
        }
        part(model, "shell", 3.5, 0.8, 2.0, 12.5, 8.0, 14.5);
        part(model, "shell", 4.2, 8.0, 2.6, 11.8, 9.4, 13.8);
        part(model, "dark", 4.1, 1.6, PortableGeneratorBlock.PANEL, 11.9, 7.6, 2.0);
        part(model, "dark", 7.2, 9.4, 4.0, 8.8, 11.2, 5.0);
        part(model, "dark", 7.2, 9.4, 11.0, 8.8, 11.2, 12.0);
        part(model, "dark", 7.2, 11.2, 4.0, 8.8, 12.0, 12.0);
        // Ring around the flywheel, and the muffler.
        part(model, "dark", 2.7, 2.0, 5.7, 3.5, 2.6, 10.9);
        part(model, "dark", 2.7, 6.4, 5.7, 3.5, 7.0, 10.9);
        part(model, "dark", 2.7, 2.6, 5.7, 3.5, 6.4, 6.3);
        part(model, "dark", 2.7, 2.6, 10.3, 3.5, 6.4, 10.9);
        part(model, "metal", 12.5, 5.0, 9.6, 13.2, 7.4, 12.4);
        part(model, "lamp", 9.9, 6.1, PortableGeneratorBlock.PANEL - 0.2, 10.7, 6.9, PortableGeneratorBlock.PANEL);
        picture(model, "generator_dial", 6.6, 6.4, PortableGeneratorBlock.PANEL, 1.8, 0.8, 0.04, false);
        for (double x : new double[]{10.1, 5.9}) {
            picture(model, "port_schuko", x, 3.7, PortableGeneratorBlock.PANEL, 1.4, 1.4, 0.04, false);
        }
        screwStrip(model, name + "_back", 3.0, 13.0, 14.5);
        return model;
    }

    /** An open tube frame on two wheels: tank above, engine and alternator inside, sockets in front. */
    private ModelFile threePhaseGenerator(String name) {
        BlockModelBuilder model = engineSet(name);
        for (double x : new double[]{1.0, 14.2}) {
            for (double z : new double[]{2.2, 13.4}) {
                part(model, "dark", x, 1.0, z, x + 0.8, 13.0, z + 0.8);
            }
            part(model, "dark", x, 12.8, 2.2, x + 0.8, 13.6, 14.2);
            part(model, "dark", x, 1.0, 3.0, x + 0.8, 1.8, 13.4);
        }
        for (double z : new double[]{2.2, 13.4}) {
            part(model, "dark", 1.8, 1.0, z, 14.2, 1.8, z + 0.8);
            part(model, "dark", 1.8, 12.8, z, 14.2, 13.6, z + 0.8);
        }
        for (double x : new double[]{0.2, 14.8}) {
            part(model, "dark", x, 0.0, 9.6, x + 1.0, 4.0, 12.4);
            part(model, "dark", x, 0.6, 9.0, x + 1.0, 3.4, 13.0);
        }
        part(model, "dark", 2.0, 0.0, 2.2, 14.0, 1.0, 3.0);
        part(model, "metal", 8.0, 1.8, 4.5, 13.0, 8.0, 11.5);
        part(model, "metal", 8.8, 8.0, 5.5, 12.2, 9.6, 10.5);
        part(model, "shell", 2.6, 2.2, 5.0, 8.0, 7.8, 11.0);
        part(model, "metal", 10.0, 5.0, 11.5, 12.0, 9.4, 13.3);
        part(model, "shell", 2.2, 10.0, 3.4, 13.8, 13.0, 13.0);
        part(model, "dark", 7.2, 13.0, 7.2, 8.8, 13.6, 8.8);
        // Ring around the flywheel.
        part(model, "dark", 13.0, 2.4, 5.2, 13.8, 3.0, 10.8);
        part(model, "dark", 13.0, 7.4, 5.2, 13.8, 8.0, 10.8);
        double front = ThreePhaseGeneratorBlock.PANEL;
        part(model, "dark", 1.0, 4.0, front, 15.0, 10.4, 2.2);
        for (int i = 0; i < 3; i++) {
            double x = 12.4 - 4.4 * i;
            part(model, "lamp", x - 0.4, 9.2, front - 0.2, x + 0.4, 10.0, front);
            picture(model, i == 1 ? "port_cee_16" : "port_schuko", x, 6.8, front, i == 1 ? 1.9 : 1.6, i == 1 ? 1.9 : 1.6, 0.04, false);
        }
        screwStrip(model, name + "_back", 0.5, 15.5, 14.2);
        return model;
    }

    private ModelFile handCrank(String name, boolean withCrank) {
        BlockModelBuilder model = models().withExistingParent(name, mcLoc("block/block")).texture("particle", modLoc("block/generator_hand_crank_shell"))
            .texture("shell", modLoc("block/generator_hand_crank_shell")).texture("dark", modLoc("block/generator_dark"))
            .texture("metal", modLoc("block/generator_metal"));
        part(model, "dark", 3.6, 0.0, 4.5, 12.4, 0.9, 14.0);
        part(model, "shell", 5.0, 0.9, 5.0, 11.0, 9.0, 12.0);
        part(model, "metal", 4.7, 9.0, 4.7, 11.3, 9.6, 12.3);
        // Bearing of the crank, and the end of the dynamo.
        part(model, "metal", 4.2, 5.0, 7.2, 5.0, 7.6, 9.8);
        part(model, "metal", 11.0, 2.6, 6.0, 12.0, 7.6, 11.0);
        picture(model, "generator_dial", 8.0, 6.6, 5.0, 2.2, 1.0, 0.04, false);
        screwStrip(model, "generator_hand_crank_back", 3.0, 13.0, 12.0);
        if (withCrank) {
            part(model, "metal", 2.6, 5.9, 8.1, 4.2, 6.7, 8.9);
            part(model, "metal", 2.6, 6.0, 8.2, 3.2, 9.8, 8.8);
            part(model, "dark", 1.2, 9.1, 8.0, 3.2, 10.0, 9.0);
        }
        return model;
    }

    /** Cells in a thin frame on four legs, turned towards the front, and a box with a screw at either end. */
    private ModelFile solarPanel(String panel, String name, int tilt) {
        boolean lenses = panel.endsWith("concentrator");
        float middle = (float) SolarPanelBlock.middle(tilt);
        float angle = -22.5F * tilt;
        BlockModelBuilder model = models().withExistingParent(name, mcLoc("block/block")).texture("particle", texture(panel, "_cells"))
            .texture("cells", texture(panel, "_cells")).texture("back", texture(panel, "_bottom")).texture("frame", modLoc("block/solar_panel_frame"));
        float[][] rails = {{0, 0, 16, 0.7F}, {0, 15.3F, 16, 16}, {0, 0.7F, 0.7F, 15.3F}, {15.3F, 0.7F, 16, 15.3F}};
        for (float[] r : rails) {
            model.element().from(r[0], middle - 0.4F, r[1]).to(r[2], middle + 0.4F, r[3])
                .rotation().angle(angle).axis(Direction.Axis.X).origin(8, middle, 8).end()
                .allFaces((side, face) -> face.texture("#frame")).end();
        }
        model.element().from(0.7F, middle - 0.2F, 0.7F).to(15.3F, middle + 0.2F, 15.3F)
            .rotation().angle(angle).axis(Direction.Axis.X).origin(8, middle, 8).end()
            .face(Direction.UP).uvs(0, 0, 16, 16).texture("#cells").end().face(Direction.DOWN).uvs(0, 0, 16, 16).texture("#back").end().end();
        for (int i = 0; lenses && i < 9; i++) {
            float x = 1.4F + 4.6F * (i % 3);
            float z = 1.4F + 4.6F * (i / 3);
            model.texture("lens", modLoc("block/solar_panel_lens"));
            model.element().from(x, middle + 0.2F, z).to(x + 4.0F, middle + 1.0F, z + 4.0F)
                .rotation().angle(angle).axis(Direction.Axis.X).origin(8, middle, 8).end()
                .allFaces((side, face) -> face.texture("#lens").uvs(0, 0, 16, side == Direction.UP ? 16 : 3)).end();
        }
        double slope = Math.tan(Math.toRadians(22.5 * tilt));
        for (double z : new double[]{2.6, 13.4}) {
            double top = middle - 0.3 + (z - 8.0) * slope;
            for (double x : new double[]{1.4, 13.8}) {
                part(model, "frame", x, 0.0, z - 0.4, x + 0.8, Math.max(0.5, top), z + 0.4);
            }
        }
        for (boolean behind : new boolean[]{false, true}) {
            double z = behind ? 14.8 : 0.0;
            part(model, "frame", 7.5, 0.0, z + 0.3, 8.5, 2.6, z + 0.9);
            part(model, "frame", 6.4, 2.4, z + 0.04, 9.6, 5.0, z + 1.16);
            picture(model, behind ? "screw_minus" : "screw_plus", 8.0, 3.7, behind ? 15.96 : 0.04, 1.1, 1.1, 0.04, behind);
        }
        return model;
    }

    private void horizontal(Block block, ModelFile model) {
        horizontal(block, state -> model);
        simpleBlockItem(block, model);
    }

    private void horizontal(Block block, Function<BlockState, ModelFile> model) {
        getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder()
            .modelFile(model.apply(state))
            .rotationY(((int) state.getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot() + 180) % 360)
            .build());
    }

    private ResourceLocation texture(String name, String suffix) {
        return modLoc("block/" + name + suffix);
    }
}
