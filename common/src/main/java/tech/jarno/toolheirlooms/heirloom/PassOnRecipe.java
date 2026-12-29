package tech.jarno.toolheirlooms.heirloom;

import com.mojang.serialization.MapCodec;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import tech.jarno.toolheirlooms.ModContent;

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
        if (input.ingredientCount() != 2) {
            return ItemStack.EMPTY;
        }
        ItemStack keepsake = ItemStack.EMPTY;
        ItemStack tool = ItemStack.EMPTY;
        for (ItemStack stack : input.items()) {
            if (stack.is(ModContent.keepsake())) {
                keepsake = stack;
            } else if (!stack.isEmpty()) {
                tool = stack;
            }
        }

        Lineage lineage = keepsake.get(ModContent.LINEAGE);
        ToolKind kind = keepsake.get(ModContent.TOOL_KIND);
        if (lineage == null || lineage.isEmpty() || kind == null || !kind.includes(tool) || tool.has(ModContent.LINEAGE)) {
            return ItemStack.EMPTY;
        }
        ItemStack heirloom = tool.copyWithCount(1);
        heirloom.set(ModContent.LINEAGE, lineage);
        return heirloom;
    }

    @Override
    public RecipeSerializer<PassOnRecipe> getSerializer() {
        return SERIALIZER;
    }
}
