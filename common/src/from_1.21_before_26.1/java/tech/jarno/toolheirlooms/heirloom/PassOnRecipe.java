package tech.jarno.toolheirlooms.heirloom;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.Level;

/** A keepsake and a tool of the same kind that isn't an heirloom yet make an heirloom. */
public class PassOnRecipe extends CustomRecipe {

    public static final RecipeSerializer<PassOnRecipe> SERIALIZER = new SimpleCraftingRecipeSerializer<>(PassOnRecipe::new);

    public PassOnRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !PassingOn.craft(input.items()).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return PassingOn.craft(input.items());
    }

    /** Nothing stays behind. Some mods have tools that you get back after crafting with them, and then there would be two. */
    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        return NonNullList.withSize(input.size(), ItemStack.EMPTY);
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return SERIALIZER;
    }
}
