package com.ostapyrih.voltcraft.block.wiring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TimerSwitchTest {
    @Test
    void theDayBeginsAtSix() {
        assertEquals("06:00", TimerSwitchBlockEntity.clock(TimerSwitchBlockEntity.minuteOf(0)));
        assertEquals("12:00", TimerSwitchBlockEntity.clock(TimerSwitchBlockEntity.minuteOf(6000)));
        assertEquals("00:00", TimerSwitchBlockEntity.clock(TimerSwitchBlockEntity.minuteOf(24000 * 5 + 18000)));
    }

    @Test
    void staysOnOverMidnight() {
        assertTrue(TimerSwitchBlockEntity.isOnAt(23 * 60, 22 * 60, 6 * 60));
        assertTrue(TimerSwitchBlockEntity.isOnAt(5 * 60, 22 * 60, 6 * 60));
        assertFalse(TimerSwitchBlockEntity.isOnAt(6 * 60, 22 * 60, 6 * 60));
        assertFalse(TimerSwitchBlockEntity.isOnAt(12 * 60, 12 * 60, 12 * 60));
    }
}
