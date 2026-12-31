package com.ostapyrih.voltcraft.datagen;

import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.block.generation.FoldingPanelBlock;
import com.ostapyrih.voltcraft.block.portable.PortablePower;
import com.ostapyrih.voltcraft.block.portable.PortablePowerBlock;
import com.ostapyrih.voltcraft.block.conversion.FeInverterBlock;
import com.ostapyrih.voltcraft.block.storage.BatteryBenchBlock;
import com.ostapyrih.voltcraft.block.storage.MainsChargerBlock;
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
import com.ostapyrih.voltcraft.block.storage.CapacitorBankBlock;
import com.ostapyrih.voltcraft.block.generation.ThreePhaseGeneratorBlock;
import com.ostapyrih.voltcraft.block.conversion.ThreePhaseRectifierBlock;
import com.ostapyrih.voltcraft.block.storage.BatteryChargerBlock;
import com.ostapyrih.voltcraft.block.switchgear.CircuitBreakerBlock;
import com.ostapyrih.voltcraft.block.switchgear.ContactorRelayBlock;
import com.ostapyrih.voltcraft.block.switchgear.FuseBoxBlock;
import com.ostapyrih.voltcraft.block.switchgear.KnifeSwitchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import java.util.Locale;
import java.util.function.Function;
import com.ostapyrih.voltcraft.Voltcraft;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.cable.InsulatedCableBlock;
import com.ostapyrih.voltcraft.block.conversion.AbstractPowerConverterBlock;
import com.ostapyrih.voltcraft.block.conversion.EuConverterBlock;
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
        } else if (block instanceof PanelBlock) {
            panel(name, block);
        } else if (block instanceof LightSwitchBlock) {
            ModelFile off = plate(name, name, 10, 10, 2);
            ModelFile on = plate(name + "_on", name + "_on", 10, 10, 2);
            getVariantBuilder(block).forAllStates(state -> onWall(state.getValue(LightSwitchBlock.ON) ? on : off,
                state.getValue(FixtureBlock.FACING)));
            simpleBlockItem(block, off);
        } else if (block instanceof FixtureBlock) {
            boolean lead = block instanceof OutletBlock outlet && outlet.isLead();
            ModelFile model = lead ? plate(name, "extension_lead", 14, 6, 3)
                : block instanceof OutletBlock outlet && outlet.type().lines() == 3 ? plate(name, name, 12, 12, 4)
                : block instanceof OutletBlock outlet ? plate(name, name, outlet.outlets() == 1 || outlet.supply() != null ? 10 : 14, 10, 2)
                : block instanceof DcTerminalBlock ? plate(name, name, 10, 10, (int) DcTerminalBlock.DEPTH)
                : plate(name, name, 10, 10, 4);
            getVariantBuilder(block).forAllStates(state -> onWall(model, state.getValue(FixtureBlock.FACING)));
            simpleBlockItem(block, model);
        } else if (block instanceof AbstractPowerConverterBlock || block instanceof EuConverterBlock) {
            // North = output pair and sockets, south = input pair, east = AC pair of an inverter.
            horizontal(block, directional(name, "_right", "_left"));
        } else if (block instanceof BatteryBenchBlock) {
            horizontal(block, models().orientable(name, texture(name, "_side"), texture(name, "_front"), texture(name, "_top")));
        } else if (block instanceof BatteryChargerBlock) {
            horizontal(block, chargerTray(name));
        } else if (block instanceof PortablePowerBlock power) {
            boolean station = power.model().isStation();
            portable(block, station ? powerStation(name, power.model()) : powerBank(name, power.model()), station ? 0.72F : 1.9F, station ? 5.0F : 0.6F);
        } else if (block instanceof FoldingPanelBlock panel) {
            portable(block, foldingPanel(name, panel), (float) (7.5 / panel.halfLength()), 0.4F);
        } else if (block instanceof ThreePhaseRectifierBlock || block instanceof MainsChargerBlock || block instanceof FeInverterBlock) {
            horizontal(block, directional(name, "_right", "_left"));
        } else if (block instanceof CapacitorBankBlock) {
            horizontal(block, directional(name, "_side", "_side"));
        } else if (block instanceof PortableGeneratorBlock || block instanceof ThreePhaseGeneratorBlock) {
            ModelFile stopped = block instanceof PortableGeneratorBlock ? directional(name, "_side", "_side")
                : directional(name, "_right", "_left");
            ModelFile running = models().withExistingParent(name + "_running", modLoc("block/" + name))
                .texture("north", texture(name, "_front_running"));
            horizontal(block, state -> state.getValue(PortableGeneratorBlock.RUNNING) ? running : stopped);
            simpleBlockItem(block, stopped);
        } else if (block instanceof KnifeSwitchBlock) {
            twoStates(name, block, KnifeSwitchBlock.OPEN, "_open");
        } else if (block instanceof ContactorRelayBlock) {
            twoStates(name, block, ContactorRelayBlock.CLOSED, "_closed");
        } else if (block instanceof CircuitBreakerBlock) {
            twoStates(name, block, CircuitBreakerBlock.TRIPPED, "_tripped");
        } else if (block instanceof FuseBoxBlock) {
            ModelFile good = cubeAll(block);
            ModelFile blown = models().cubeAll(name + "_blown", texture(name, "_blown"));
            ModelFile empty = models().cubeAll(name + "_empty", texture(name, "_empty"));
            getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(!state.getValue(FuseBoxBlock.HAS_FUSE) ? empty : state.getValue(FuseBoxBlock.BLOWN) ? blown : good)
                .build());
            simpleBlockItem(block, empty);
        } else if (block instanceof HandCrankGeneratorBlock) {
            // Terminals on the front and back only.
            horizontal(block, directional(name, "_side", "_side"));
        } else if (block instanceof SolarPanelBlock) {
            horizontal(block, models().slab(name, texture(name, "_side"), texture(name, "_bottom"), texture(name, "_top")));
        } else if (block instanceof BatteryBlock || block instanceof BatteryRackBlock
            || block instanceof CreativeGeneratorBlock || block instanceof CreativeLoadBlock) {
            horizontal(block, models().cubeBottomTop(name,
                texture(name, "_side"), texture(name, "_bottom"), texture(name, "_top")));
        } else if (block instanceof InsulatedCableBlock) {
            insulatedCable(name, block);
        } else {
            simpleBlockWithItem(block, cubeAll(block));
        }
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
            {5.1F, 1, 5.2F, 5.5F, 1.9F, 11.3F}, {7.8F, 1, 5.2F, 8.2F, 1.9F, 11.3F}, {10.5F, 1, 5.2F, 10.9F, 1.9F, 11.3F}};
        for (float[] b : boxes) {
            model.element().from(b[0], b[1], b[2]).to(b[3], b[4], b[5])
                .allFaces((side, face) -> face.texture(side == Direction.UP ? "#top" : "#side")).end();
        }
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
    private void port(BlockModelBuilder model, PlugType type, double x, double y, double z, boolean behind) {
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
    private void picture(BlockModelBuilder model, String picture, double x, double y, double z, double halfWidth, double halfHeight,
                         double depth, boolean behind) {
        model.texture(picture, modLoc("block/" + picture));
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

    private ModelFile directional(String name, String east, String west) {
        return models().cube(name,
                texture(name, "_bottom"), texture(name, "_top"),
                texture(name, "_front"), texture(name, "_back"),
                texture(name, east), texture(name, west))
            .texture("particle", texture(name, "_front"));
    }

    /** One model turned to the block's horizontal facing, with the model facing north. */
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

    /** One texture on all faces, and another one ({@code name + suffix}) while {@code property} is set. */
    private void twoStates(String name, Block block, BooleanProperty property, String suffix) {
        ModelFile off = cubeAll(block);
        ModelFile on = models().cubeAll(name + suffix, texture(name, suffix));
        getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder()
            .modelFile(state.getValue(property) ? on : off)
            .build());
        simpleBlockItem(block, off);
    }

    private ResourceLocation texture(String name, String suffix) {
        return modLoc("block/" + name + suffix);
    }
}
