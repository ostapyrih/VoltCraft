package com.ostapyrih.voltcraft.block.wiring;


import java.util.TreeSet;
import java.util.Set;
import com.ostapyrih.voltcraft.simulation.grid.Earthing;
import com.mojang.serialization.Codec;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.grid.WireNodes;
import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import com.ostapyrih.voltcraft.simulation.wire.WireHost;
import com.ostapyrih.voltcraft.simulation.wire.WireRun;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

/** The thin wires in one block space. Holds data only, it never ticks. */
public class WiringBlockEntity extends BlockEntity implements WireHost {
    public static final ModelProperty<List<WireRun>> RUNS = new ModelProperty<>();
    private static final Codec<List<WireRun>> CODEC = WireRun.CODEC.listOf();
    private static final String KEY = "wires";

    private static final int MAX_WIRES = 6;

    /** Lane for one more wire of {@code color} on {@code face}; -1 when there is no room. */
    int freeLane(Direction face, @Nullable WireColor color) {
        if (hasRoom(face, WireRun.laneOf(color))) {
            return WireRun.laneOf(color);
        }
        for (int lane = WireRun.FIRST_SPARE_LANE; color != null && lane < WireRun.LANES; lane++) {
            if (hasRoom(face, lane)) {
                return lane;
            }
        }
        return -1;
    }

    private static final String CUT_KEY = "cut";
    private List<WireRun> runs = List.of();
    /** Ends a player cut off a terminal; they must not join it again by themselves. */
    private final Set<Integer> cuts = new TreeSet<>();
    @Nullable
    private VoxelShape shape;
    private List<WireShapes.Laid> shaped = List.of();

    public WiringBlockEntity(BlockPos pos, BlockState state) {
        super(VoltcraftBlockEntityTypes.WIRING, pos, state);
    }

    @Override
    public List<WireRun> runs() {
        return runs;
    }

    /** A few single wires to a face, or one mains cable. */
    public boolean hasRoom(Direction face, int lane) {
        return runs.stream().filter(run -> run.face() == face).count() < MAX_WIRES && runs.stream().noneMatch(run -> run.face() == face
            && (run.lane() == lane || run.isMains() || lane == WireRun.MAINS_LANE));
    }

    /** Puts {@code run} in the place of the wire on the same face and lane, if any. */
    public void put(WireRun run) {
        List<WireRun> next = new ArrayList<>(runs);
        next.removeIf(old -> old.face() == run.face() && old.lane() == run.lane());
        next.add(run);
        set(next);
    }

    void remove(WireRun run) {
        List<WireRun> next = new ArrayList<>(runs);
        next.remove(run);
        for (Direction side : Direction.values()) {
            cuts.remove(cutKey(run, side));
        }
        set(next);
    }

    private void set(List<WireRun> next) {
        runs = List.copyOf(next);
        shape = null;
        setChanged();
        if (level instanceof ServerLevel world) {
            GridManager.get(world).putWireHost(this);
            world.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static int cutKey(WireRun run, Direction side) {
        return (run.face().get3DDataValue() * 16 + run.lane()) * 8 + side.get3DDataValue();
    }

    boolean isCut(WireRun run, Direction side) {
        return cuts.contains(cutKey(run, side));
    }

    void setCut(WireRun run, Direction side, boolean cut) {
        if (cut ? cuts.add(cutKey(run, side)) : cuts.remove(cutKey(run, side))) {
            setChanged();
        }
    }

    VoxelShape shape() {
        // The blocks around may have changed since.
        List<WireShapes.Laid> now = runs.stream().map(run -> WireShapes.laid(level, worldPosition, run)).toList();
        if (shape == null || !now.equals(shaped)) {
            shaped = now;
            shape = WireShapes.shape(now);
        }
        return shape;
    }

    /** The wire at a point of the world, or the nearest one. */
    @Nullable
    public WireRun runAt(@Nullable Vec3 hit) {
        if (hit == null || runs.isEmpty()) {
            return runs.isEmpty() ? null : runs.getFirst();
        }
        Vec3 pixel = hit.subtract(Vec3.atLowerCornerOf(worldPosition)).scale(16.0);
        WireRun best = null;
        double nearest = Double.MAX_VALUE;
        for (WireRun run : runs) {
            for (WireShapes.Piece piece : WireShapes.pieces(WireShapes.laid(level, worldPosition, run))) {
                double distance = piece.box().distanceToSqr(pixel);
                if (distance < nearest) {
                    nearest = distance;
                    best = run;
                }
            }
        }
        return best;
    }

    @Override
    public BlockPos[] probeNodes(@Nullable Vec3 hit) {
        WireRun run = runAt(hit);
        return run == null || Earthing.isEarth(run) ? null : run.cores().stream().map(core -> WireNodes.run(worldPosition, run, core)).toArray(BlockPos[]::new);
    }

    @Override
    public void burn(ServerLevel world, int slot) {
        WireRun run = run(WireNodes.runFace(slot), WireNodes.runLane(slot));
        if (run != null) {
            WireLaying.smoke(world, worldPosition);
            WireLaying.remove(world, worldPosition, run, false);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel world) {
            GridManager.get(world).putWireHost(this);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        CODEC.encodeStart(NbtOps.INSTANCE, runs).result().ifPresent(list -> tag.put(KEY, list));
        if (!cuts.isEmpty()) {
            tag.putIntArray(CUT_KEY, List.copyOf(cuts));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        cuts.clear();
        for (int key : tag.getIntArray(CUT_KEY)) {
            cuts.add(key);
        }
        runs = tag.contains(KEY) ? CODEC.parse(NbtOps.INSTANCE, tag.get(KEY)).result().map(List::copyOf).orElse(List.of()) : List.of();
        shape = null;
        if (level != null && level.isClientSide()) {
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        // An empty tag means the last wire is gone; the default handler would skip it.
        loadWithComponents(packet.getTag(), registries);
    }

    @Override
    public ModelData getModelData() {
        return ModelData.of(RUNS, runs);
    }
}
