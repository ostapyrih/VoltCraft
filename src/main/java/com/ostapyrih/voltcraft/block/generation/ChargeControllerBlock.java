package com.ostapyrih.voltcraft.block.generation;

import com.ostapyrih.voltcraft.block.DeviceOutlines;
import com.ostapyrih.voltcraft.block.TurnedShape;
import com.ostapyrih.voltcraft.block.conversion.AbstractPowerConverterBlock;
import com.ostapyrih.voltcraft.block.entity.generation.ChargeControllerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.mojang.serialization.MapCodec;
import org.jetbrains.annotations.Nullable;

/**
 * Solar MPPT Charge Controller block.
 * Input (Back): Solar PV array string (15 - 150V DC).
 * Output (Front): Regulated DC Battery bus (12V, 24V, or 48V nominal).
 */
public class ChargeControllerBlock extends AbstractPowerConverterBlock {

    public static final MapCodec<ChargeControllerBlock> CODEC = simpleCodec(ChargeControllerBlock::new);

    public ChargeControllerBlock(Properties settings) {
        super(settings);
    }

    @Override
    protected MapCodec<? extends AbstractPowerConverterBlock> codec() {
        return CODEC;
    }

    @Override
    public String getConverterDisplayName() {
        return "MPPT Solar Charge Controller";
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ChargeControllerBlockEntity(pos, state);
    }

    @Override
    protected TurnedShape outline() {
        return DeviceOutlines.CONTROLLER;
    }
}
