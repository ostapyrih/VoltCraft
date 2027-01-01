package com.ostapyrih.voltcraft.block.wiring;

import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.sound.VoltcraftSounds;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** The clock of a timer switch. Times are in minutes after midnight; the day of the game begins at six. */
public class TimerSwitchBlockEntity extends FixtureBlockEntity implements Adjustable {
    private static final int DAY_MINUTES = 1440;
    private static final int STEP_MINUTES = 15;
    private static final int LOOK_TICKS = 10;
    private int onAt = 18 * 60;
    private int offAt = 23 * 60;
    /** What the clock asked for last; a hand on the button is overruled only when this changes. */
    private boolean wanted;

    public TimerSwitchBlockEntity(BlockPos pos, BlockState state) {
        super(VoltcraftBlockEntityTypes.TIMER_SWITCH, pos, state);
    }

    public static int minuteOf(long dayTime) {
        return (int) Math.floorMod(dayTime * DAY_MINUTES / 24000 + 6 * 60, (long) DAY_MINUTES);
    }

    public static String clock(int minute) {
        return String.format(Locale.ROOT, "%02d:%02d", minute / 60, minute % 60);
    }

    public String display() {
        return level == null ? clock(0) : clock(minuteOf(level.getDayTime()));
    }

    static boolean isOnAt(int minute, int onAt, int offAt) {
        return onAt <= offAt ? minute >= onAt && minute < offAt : minute >= onAt || minute < offAt;
    }

    void tick() {
        if (level instanceof ServerLevel world && (world.getGameTime() + worldPosition.hashCode()) % LOOK_TICKS == 0) {
            boolean now = isOnAt(minuteOf(world.getDayTime()), onAt, offAt);
            if (now != wanted) {
                wanted = now;
                setChanged();
                if (getBlockState().getValue(LightSwitchBlock.ON) != now) {
                    world.setBlock(worldPosition, getBlockState().setValue(LightSwitchBlock.ON, now), Block.UPDATE_ALL);
                    VoltcraftSounds.play(world, worldPosition, VoltcraftSounds.WALL_SWITCH);
                    GridManager.get(world).markTopologyDirty();
                }
            }
        }
    }

    @Override
    public Component settingsTitle(int part) {
        return getBlockState().getBlock().getName();
    }

    @Override
    public List<Setting> settings(int part) {
        return List.of(new Setting(Component.translatable("voltcraft.timer.on"), Component.literal(clock(onAt))),
            new Setting(Component.translatable("voltcraft.timer.off"), Component.literal(clock(offAt))));
    }

    @Override
    public void adjust(int part, int setting, int steps) {
        // The outer buttons go by whole hours.
        int minutes = Math.abs(steps) > 1 ? Integer.signum(steps) * 60 : steps * STEP_MINUTES;
        if (setting == 0) {
            onAt = Math.floorMod(onAt + minutes, DAY_MINUTES);
        } else {
            offAt = Math.floorMod(offAt + minutes, DAY_MINUTES);
        }
        setChanged();
        if (level instanceof ServerLevel world) {
            world.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("onAt", onAt);
        tag.putInt("offAt", offAt);
        tag.putBoolean("wanted", wanted);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        onAt = tag.getInt("onAt");
        offAt = tag.getInt("offAt");
        wanted = tag.getBoolean("wanted");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
