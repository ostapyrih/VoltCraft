package com.ostapyrih.voltcraft.datagen;

import com.ostapyrih.voltcraft.Voltcraft;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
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
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ModelFile;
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
        } else if (block instanceof HandCrankGeneratorBlock || block instanceof PortableGeneratorBlock) {
            // Terminals on the front and back only.
            horizontal(block, directional(name, "_side", "_side"));
        } else if (block instanceof SolarPanelBlock) {
            horizontal(block, models().slab(name, texture(name, "_side"), texture(name, "_bottom"), texture(name, "_top")));
        } else if (block instanceof BatteryBlock || block instanceof BatteryRackBlock
            || block instanceof CreativeGeneratorBlock || block instanceof CreativeLoadBlock) {
            horizontal(block, models().cubeBottomTop(name,
                texture(name, "_side"), texture(name, "_bottom"), texture(name, "_top")));
        } else {
            simpleBlockWithItem(block, cubeAll(block));
        }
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
        getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder()
            .modelFile(model)
            .rotationY(((int) state.getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot() + 180) % 360)
            .build());
        simpleBlockItem(block, model);
    }

    private ResourceLocation texture(String name, String suffix) {
        return modLoc("block/" + name + suffix);
    }
}
