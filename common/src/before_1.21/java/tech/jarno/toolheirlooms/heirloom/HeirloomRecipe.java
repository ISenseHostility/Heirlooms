package tech.jarno.toolheirlooms.heirloom;

import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.Level;

/** Passing on a keepsake to a new tool, and retiring an old tool. PassingOn has the rules. */
public class HeirloomRecipe extends CustomRecipe {

    public static final RecipeSerializer<HeirloomRecipe> PASS_ON = new SimpleCraftingRecipeSerializer<>((id, category) -> new HeirloomRecipe(id, category, false));
    public static final RecipeSerializer<HeirloomRecipe> RETIRE = new SimpleCraftingRecipeSerializer<>((id, category) -> new HeirloomRecipe(id, category, true));

    private final boolean retire;

    public HeirloomRecipe(ResourceLocation id, CraftingBookCategory category, boolean retire) {
        super(id, category);
        this.retire = retire;
    }

    @Override
    public boolean matches(CraftingContainer grid, Level level) {
        return !PassingOn.craft(grid.getItems(), retire).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingContainer grid, RegistryAccess registries) {
        return PassingOn.craft(grid.getItems(), retire);
    }

    /** Nothing stays behind. Some mods have tools that you get back after crafting with them, and then there would be two. */
    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer grid) {
        return NonNullList.withSize(grid.getContainerSize(), ItemStack.EMPTY);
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
