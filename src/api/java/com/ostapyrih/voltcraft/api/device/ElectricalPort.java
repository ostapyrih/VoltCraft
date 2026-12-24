package com.ostapyrih.voltcraft.api.device;

import java.util.List;

/** Live side of an {@link InputSpec} or {@link OutputSpec}. Server only; on the client it always reads nothing. */
public interface ElectricalPort {
    PortReading reading();

    /** Each line of a three-phase port against neutral, L1 first; for any other port just {@link #reading()}. Since 1.1. */
    default List<PortReading> lines() {
        return List.of(reading());
    }

    /** Since 1.1. */
    default PhaseOrder phaseOrder() {
        return PhaseOrder.NONE;
    }

    default PortStatus status() {
        return reading().status();
    }

    default boolean isPowered() {
        return reading().isPowered();
    }

    /** Whether it disconnected itself and waits for {@link #reset()}. */
    boolean isLatched();

    /** Reconnects after {@link PortStatus#SURGE} or {@link PortStatus#TRIPPED}. */
    void reset();
}
