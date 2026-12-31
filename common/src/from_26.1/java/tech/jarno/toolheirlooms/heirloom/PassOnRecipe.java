package tech.jarno.toolheirlooms.heirloom;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.NonNullList;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** A keepsake and a tool of the same kind that isn't an heirloom yet make an heirloom. */
public class PassOnRecipe extends CustomRecipe {

    private static final PassOnRecipe INSTANCE = new PassOnRecipe();
    public static final RecipeSerializer<PassOnRecipe> SERIALIZER =
            new RecipeSerializer<>(MapCodec.unit(INSTANCE), StreamCodec.unit(INSTANCE));

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !assemble(input).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        return PassingOn.craft(input.items());
    }

    /** Nothing stays behind. Some mods have tools that you get back after crafting with them, and then there would be two. */
    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        return NonNullList.withSize(input.size(), ItemStack.EMPTY);
    }

    @Override
    public RecipeSerializer<PassOnRecipe> getSerializer() {
        return SERIALIZER;
    }
}
