package com.ostapyrih.voltcraft.sound;

import com.ostapyrih.voltcraft.Voltcraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

/**
 * Every sound of the mod. Loudness, pitch and range of each one are in {@code VoltcraftSoundProvider},
 * so callers play them as they are.
 */
public final class VoltcraftSounds {
    public static final SoundEvent GENERATOR_PULL = register("generator_pull");
    public static final SoundEvent GENERATOR_START = register("generator_start");
    public static final SoundEvent GENERATOR_IDLE = register("generator_idle");
    public static final SoundEvent GENERATOR_LOAD = register("generator_load");
    public static final SoundEvent GENERATOR_STOP = register("generator_stop");
    public static final SoundEvent GENERATOR_STALL = register("generator_stall");
    public static final SoundEvent GENERATOR_REFUEL = register("generator_refuel");
    public static final SoundEvent HAND_CRANK = register("hand_crank");
    public static final SoundEvent TRANSFORMER_HUM = register("transformer_hum");
    public static final SoundEvent INVERTER_FAN = register("inverter_fan");
    public static final SoundEvent BREAKER_SWITCH = register("breaker_switch");
    public static final SoundEvent BREAKER_TRIP = register("breaker_trip");
    public static final SoundEvent WALL_SWITCH = register("wall_switch");
    public static final SoundEvent KNIFE_SWITCH_CLOSE = register("knife_switch_close");
    public static final SoundEvent KNIFE_SWITCH_OPEN = register("knife_switch_open");
    public static final SoundEvent CONTACTOR_CLOSE = register("contactor_close");
    public static final SoundEvent CONTACTOR_OPEN = register("contactor_open");
    public static final SoundEvent FUSE_INSERT = register("fuse_insert");
    public static final SoundEvent FUSE_BLOW = register("fuse_blow");
    public static final SoundEvent PLUG_IN = register("plug_in");
    public static final SoundEvent PLUG_OUT = register("plug_out");
    public static final SoundEvent SHORT_CIRCUIT = register("short_circuit");
    public static final SoundEvent ELECTRIC_SHOCK = register("electric_shock");
    public static final SoundEvent WIRE_BURN = register("wire_burn");
    public static final SoundEvent WIRE_LAY = register("wire_lay");
    public static final SoundEvent WIRE_CUT = register("wire_cut");
    public static final SoundEvent GROUND_ROD = register("ground_rod");

    private VoltcraftSounds() {
    }

    public static void initialize() {
        // Loading the class registers the sounds.
    }

    /** Plays for everyone near, with a slight change of pitch so that repeats do not sound the same. */
    public static void play(Level level, BlockPos pos, SoundEvent sound) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 1.0F, 0.97F + 0.06F * level.random.nextFloat());
    }

    private static SoundEvent register(String name) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }
}
