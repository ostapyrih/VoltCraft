package com.ostapyrih.voltcraft.block.entity.conversion;

import net.neoforged.neoforge.energy.IEnergyStorage;

/** Extract-only FE buffer of the energy bridge; the bridge itself fills {@link #amount}. */
public final class BridgeEnergyBuffer implements IEnergyStorage {

    public final long capacity;
    public long amount;

    private final long maxExtract;
    private final java.util.function.LongConsumer onExtracted;

    BridgeEnergyBuffer(long capacity, long maxExtract, java.util.function.LongConsumer onExtracted) {
        this.capacity = capacity;
        this.maxExtract = maxExtract;
        this.onExtracted = onExtracted;
    }

    @Override
    public int receiveEnergy(int toReceive, boolean simulate) {
        return 0;
    }

    @Override
    public int extractEnergy(int toExtract, boolean simulate) {
        int extracted = (int) Math.max(0L, Math.min(toExtract, Math.min(maxExtract, amount)));
        if (!simulate && extracted > 0) {
            amount -= extracted;
            onExtracted.accept(extracted);
        }
        return extracted;
    }

    @Override
    public int getEnergyStored() {
        return (int) Math.min(Integer.MAX_VALUE, amount);
    }

    @Override
    public int getMaxEnergyStored() {
        return (int) Math.min(Integer.MAX_VALUE, capacity);
    }

    @Override
    public boolean canExtract() {
        return true;
    }

    @Override
    public boolean canReceive() {
        return false;
    }
}
