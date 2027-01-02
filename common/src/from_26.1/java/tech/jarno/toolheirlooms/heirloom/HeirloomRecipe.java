package tech.jarno.toolheirlooms.heirloom;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.NonNullList;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** Passing on a keepsake to a new tool, and retiring an old tool. PassingOn has the rules. */
public class HeirloomRecipe extends CustomRecipe {

    public static final RecipeSerializer<HeirloomRecipe> PASS_ON = serializer(new HeirloomRecipe(false));
    public static final RecipeSerializer<HeirloomRecipe> RETIRE = serializer(new HeirloomRecipe(true));

    private final boolean retire;

    public HeirloomRecipe(boolean retire) {
        this.retire = retire;
    }

    private static RecipeSerializer<HeirloomRecipe> serializer(HeirloomRecipe recipe) {
        return new RecipeSerializer<>(MapCodec.unit(recipe), StreamCodec.unit(recipe));
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !assemble(input).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        return PassingOn.craft(input.items(), retire);
    }

    /** Nothing stays behind. Some mods have tools that you get back after crafting with them, and then there would be two. */
    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        return NonNullList.withSize(input.size(), ItemStack.EMPTY);
    }

    @Override
    public RecipeSerializer<HeirloomRecipe> getSerializer() {
        return retire ? RETIRE : PASS_ON;
    }
}
