package com.ostapyrih.voltcraft.datagen;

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
            if (!(item instanceof BlockItem)) {
                itemModels().basicItem(item);
            }
        });
    }

    private void registerBlock(String name, Block block) {
        if (block instanceof AbstractPowerConverterBlock || block instanceof EuConverterBlock) {
            // North = output (+ / L), east = output (- / N), south = input (+ / L), west = input (- / N).
            horizontal(block, directional(name, "_right", "_left"));
        } else if (block instanceof BatteryChargerBlock) {
            horizontal(block, directional(name, "_minus", "_plus"));
        } else if (block instanceof ThreePhaseRectifierBlock) {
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
            twoStates(name, block, FuseBoxBlock.BLOWN, "_blown");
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
