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

/** Passing on a keepsake to a new tool, and retiring an old tool. PassingOn has the rules. */
public class HeirloomRecipe extends CustomRecipe {

    public static final RecipeSerializer<HeirloomRecipe> PASS_ON = new SimpleCraftingRecipeSerializer<>(category -> new HeirloomRecipe(category, false));
    public static final RecipeSerializer<HeirloomRecipe> RETIRE = new SimpleCraftingRecipeSerializer<>(category -> new HeirloomRecipe(category, true));

    private final boolean retire;

    public HeirloomRecipe(CraftingBookCategory category, boolean retire) {
        super(category);
        this.retire = retire;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !PassingOn.craft(input.items(), retire).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return PassingOn.craft(input.items(), retire);
    }

    /** Nothing stays behind. Some mods have tools that you get back after crafting with them, and then there would be two. */
    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        return NonNullList.withSize(input.size(), ItemStack.EMPTY);
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= (retire ? 1 : 2);
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return retire ? RETIRE : PASS_ON;
    }
}
