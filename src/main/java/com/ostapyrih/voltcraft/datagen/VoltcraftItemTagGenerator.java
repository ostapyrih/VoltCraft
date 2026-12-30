package com.ostapyrih.voltcraft.datagen;

import com.ostapyrih.voltcraft.Voltcraft;
import com.ostapyrih.voltcraft.item.VoltcraftItems;
import java.util.Comparator;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

/** Common names of the metals, so that recipes of all mods take each other's. */
public class VoltcraftItemTagGenerator extends ItemTagsProvider {
    static final Map<Item, TagKey<Item>> INGOTS = Map.of(
        VoltcraftItems.LEAD_INGOT, common("ingots/lead"),
        VoltcraftItems.NICKEL_INGOT, common("ingots/nickel"),
        VoltcraftItems.SILVER_INGOT, common("ingots/silver"),
        VoltcraftItems.ZINC_INGOT, common("ingots/zinc"),
        VoltcraftItems.ALUMINUM_INGOT, common("ingots/aluminum"),
        VoltcraftItems.LITHIUM_INGOT, common("ingots/lithium"));
    static final TagKey<Item> SILVER_NUGGETS = common("nuggets/silver");

    public VoltcraftItemTagGenerator(PackOutput output, CompletableFuture<HolderLookup.Provider> registries,
                                     CompletableFuture<TagsProvider.TagLookup<Block>> blockTags, ExistingFileHelper files) {
        super(output, registries, blockTags, Voltcraft.MOD_ID, files);
    }

    private static TagKey<Item> common(String path) {
        return ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", path));
    }

    @Override
    protected void addTags(HolderLookup.Provider registries) {
        // Sorted, or the file would come out in another order every time.
        INGOTS.entrySet().stream().sorted(Comparator.comparing(metal -> metal.getValue().location())).forEach(metal -> {
            tag(metal.getValue()).add(metal.getKey());
            tag(Tags.Items.INGOTS).addTag(metal.getValue());
        });
        tag(SILVER_NUGGETS).add(VoltcraftItems.SILVER_NUGGET);
        tag(Tags.Items.NUGGETS).addTag(SILVER_NUGGETS);
    }
}
