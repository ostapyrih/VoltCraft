package com.ostapyrih.voltcraft.api.device;

/** Live side of an {@link InputSpec} or {@link OutputSpec}. Server only; on the client it always reads nothing. */
public interface ElectricalPort {
    PortReading reading();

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
