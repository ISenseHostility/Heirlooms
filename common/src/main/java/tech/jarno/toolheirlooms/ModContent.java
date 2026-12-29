package tech.jarno.toolheirlooms;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.crafting.RecipeSerializer;
import tech.jarno.toolheirlooms.heirloom.Lineage;
import tech.jarno.toolheirlooms.heirloom.PassOnRecipe;
import tech.jarno.toolheirlooms.heirloom.ToolKind;
import tech.jarno.toolheirlooms.heirloom.Usage;

import java.util.function.BiConsumer;

/** Everything the mod registers. Each loader passes in its own way to register things. */
public final class ModContent {

    /** What a tool has been used on since it was made. Changes with every use, so it must not replay the swap animation. */
    public static final DataComponentType<Usage> USAGE = DataComponentType.<Usage>builder()
            .persistent(Usage.CODEC).networkSynchronized(Usage.STREAM_CODEC).ignoreSwapAnimation().build();

    /** What the tools before this one were used on. On an heirloom and on a keepsake. */
    public static final DataComponentType<Lineage> LINEAGE = DataComponentType.<Lineage>builder()
            .persistent(Lineage.CODEC).networkSynchronized(Lineage.STREAM_CODEC).cacheEncoding().build();

    /** The kind of tool a keepsake came from, and can be passed on to. */
    public static final DataComponentType<ToolKind> TOOL_KIND = DataComponentType.<ToolKind>builder()
            .persistent(ToolKind.CODEC).networkSynchronized(ToolKind.STREAM_CODEC).build();

    private static Item keepsake;

    private ModContent() {
    }

    public static Item keepsake() {
        return keepsake;
    }

    public static void registerComponents(BiConsumer<String, DataComponentType<?>> registry) {
        registry.accept("usage", USAGE);
        registry.accept("lineage", LINEAGE);
        registry.accept("tool_kind", TOOL_KIND);
    }

    public static void registerItems(BiConsumer<String, Item> registry) {
        keepsake = new Item(new Item.Properties()
                .setId(ResourceKey.create(Registries.ITEM, Heirlooms.id("keepsake")))
                .stacksTo(1)
                .rarity(Rarity.UNCOMMON));
        registry.accept("keepsake", keepsake);
    }

    public static void registerRecipeSerializers(BiConsumer<String, RecipeSerializer<?>> registry) {
        registry.accept("pass_on", PassOnRecipe.SERIALIZER);
    }
}
