package com.ostapyrih.voltcraft.datagen;

import com.ostapyrih.voltcraft.Voltcraft;
import com.ostapyrih.voltcraft.sound.VoltcraftSounds;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.common.data.SoundDefinition;
import net.neoforged.neoforge.common.data.SoundDefinitionsProvider;

/**
 * Generates sounds.json. A sound uses {@code sounds/<name>.ogg}, or {@code <name>_1.ogg} and on when it has
 * variants; until the first of them exists, a vanilla sound stands in. New files need a run of runData.
 */
public class VoltcraftSoundProvider extends SoundDefinitionsProvider {
    private final ExistingFileHelper files;

    public VoltcraftSoundProvider(PackOutput output, ExistingFileHelper files) {
        super(output, Voltcraft.MOD_ID, files);
        this.files = files;
    }

    @Override
    public void registerSounds() {
        sound(VoltcraftSounds.GENERATOR_PULL, 3, SoundEvents.FISHING_BOBBER_RETRIEVE, 1.0F, 0.6F, 16);
        sound(VoltcraftSounds.GENERATOR_START, 2, SoundEvents.FIRECHARGE_USE, 0.6F, 0.6F, 24);
        sound(VoltcraftSounds.GENERATOR_IDLE, 1, SoundEvents.MINECART_RIDING, 0.5F, 0.8F, 24);
        sound(VoltcraftSounds.GENERATOR_LOAD, 1, SoundEvents.MINECART_RIDING, 0.9F, 1.1F, 32);
        sound(VoltcraftSounds.GENERATOR_STOP, 1, SoundEvents.FIRE_EXTINGUISH, 0.4F, 0.6F, 24);
        sound(VoltcraftSounds.GENERATOR_STALL, 1, SoundEvents.FIRE_EXTINGUISH, 0.5F, 0.5F, 24);
        sound(VoltcraftSounds.GENERATOR_REFUEL, 2, SoundEvents.ITEM_PICKUP, 0.7F, 0.9F, 16);
        sound(VoltcraftSounds.HAND_CRANK, 3, SoundEvents.LEVER_CLICK, 0.6F, 1.4F, 16);
        sound(VoltcraftSounds.TRANSFORMER_HUM, 1, SoundEvents.BEACON_AMBIENT, 0.6F, 0.7F, 8);
        sound(VoltcraftSounds.INVERTER_FAN, 1, SoundEvents.ELYTRA_FLYING, 0.15F, 1.4F, 8);
        sound(VoltcraftSounds.BREAKER_SWITCH, 2, SoundEvents.LEVER_CLICK, 0.8F, 1.1F, 16);
        sound(VoltcraftSounds.BREAKER_TRIP, 2, SoundEvents.IRON_TRAPDOOR_CLOSE, 1.0F, 1.8F, 16);
        sound(VoltcraftSounds.WALL_SWITCH, 2, SoundEvents.LEVER_CLICK, 0.4F, 1.3F, 10);
        sound(VoltcraftSounds.KNIFE_SWITCH_CLOSE, 1, SoundEvents.LEVER_CLICK, 1.0F, 0.9F, 16);
        sound(VoltcraftSounds.KNIFE_SWITCH_OPEN, 1, SoundEvents.LEVER_CLICK, 1.0F, 0.6F, 16);
        sound(VoltcraftSounds.CONTACTOR_CLOSE, 1, SoundEvents.PISTON_EXTEND, 0.8F, 1.4F, 16);
        sound(VoltcraftSounds.CONTACTOR_OPEN, 1, SoundEvents.PISTON_CONTRACT, 0.8F, 1.4F, 16);
        sound(VoltcraftSounds.FUSE_INSERT, 1, SoundEvents.DISPENSER_DISPENSE, 1.0F, 1.5F, 12);
        sound(VoltcraftSounds.FUSE_BLOW, 2, SoundEvents.FIREWORK_ROCKET_BLAST, 0.8F, 1.6F, 16);
        sound(VoltcraftSounds.PLUG_IN, 2, SoundEvents.WOODEN_BUTTON_CLICK_ON, 0.5F, 1.2F, 10);
        sound(VoltcraftSounds.PLUG_OUT, 2, SoundEvents.WOODEN_BUTTON_CLICK_ON, 0.5F, 0.8F, 10);
        sound(VoltcraftSounds.SHORT_CIRCUIT, 3, SoundEvents.FIREWORK_ROCKET_BLAST, 0.7F, 1.6F, 24);
        sound(VoltcraftSounds.ELECTRIC_SHOCK, 2, SoundEvents.FIREWORK_ROCKET_TWINKLE, 0.5F, 1.6F, 16);
        sound(VoltcraftSounds.WIRE_BURN, 2, SoundEvents.FIRE_EXTINGUISH, 0.6F, 1.2F, 16);
        sound(VoltcraftSounds.WIRE_LAY, 3, SoundEvents.WOOL_PLACE, 0.7F, 1.3F, 12);
        sound(VoltcraftSounds.WIRE_CUT, 2, SoundEvents.SHEEP_SHEAR, 0.6F, 1.4F, 12);
        sound(VoltcraftSounds.GROUND_ROD, 3, SoundEvents.ANVIL_PLACE, 0.4F, 1.5F, 24);
    }

    /** Volume and pitch are those of the stand-in; own files play as recorded. */
    private void sound(SoundEvent event, int variants, SoundEvent standIn, float volume, float pitch, int range) {
        String name = event.getLocation().getPath();
        SoundDefinition definition = SoundDefinition.definition().subtitle("subtitles.voltcraft." + name);
        boolean own = false;
        for (int i = 1; i <= variants; i++) {
            ResourceLocation file = ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, variants == 1 ? name : name + "_" + i);
            if (files.exists(file, PackType.CLIENT_RESOURCES, ".ogg", "sounds")) {
                definition.with(sound(file).attenuationDistance(range));
                own = true;
            }
        }
        if (!own) {
            definition.with(sound(standIn.getLocation(), SoundDefinition.SoundType.EVENT)
                .volume(volume).pitch(pitch).attenuationDistance(range));
        }
        add(event, definition);
    }
}
