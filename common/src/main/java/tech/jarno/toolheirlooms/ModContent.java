package tech.jarno.toolheirlooms;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.crafting.RecipeSerializer;
import tech.jarno.toolheirlooms.compat.Compat;
import tech.jarno.toolheirlooms.heirloom.HeirloomRecipe;

import java.util.function.BiConsumer;

/** Everything the mod registers, next to the data components in ItemData. Each loader passes in its own way to register things. */
public final class ModContent {

    private static Item keepsake;

    private ModContent() {
    }

    public static Item keepsake() {
        return keepsake;
    }

    public static void registerItems(BiConsumer<String, Item> registry) {
        keepsake = new Item(Compat.itemProperties("keepsake").stacksTo(1).rarity(Rarity.UNCOMMON).fireResistant());
        registry.accept("keepsake", keepsake);
    }

    public static void registerRecipeSerializers(BiConsumer<String, RecipeSerializer<?>> registry) {
        registry.accept("pass_on", HeirloomRecipe.PASS_ON);
        registry.accept("retire", HeirloomRecipe.RETIRE);
    }
}
