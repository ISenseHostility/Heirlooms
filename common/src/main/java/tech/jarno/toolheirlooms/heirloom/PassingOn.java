package tech.jarno.toolheirlooms.heirloom;

import net.minecraft.world.item.ItemStack;
import tech.jarno.toolheirlooms.ModContent;
import tech.jarno.toolheirlooms.compat.ItemData;

import java.util.List;

/** What PassOnRecipe crafts. The recipe itself is a bit different in every version of Minecraft. */
final class PassingOn {

    private PassingOn() {
    }

    /** An heirloom if there's only a keepsake and a tool of the same kind that isn't an heirloom yet, nothing otherwise. */
    static ItemStack craft(List<ItemStack> grid) {
        ItemStack keepsake = ItemStack.EMPTY;
        ItemStack tool = ItemStack.EMPTY;
        int items = 0;
        for (ItemStack stack : grid) {
            if (stack.isEmpty()) {
                continue;
            }
            items++;
            if (stack.is(ModContent.keepsake())) {
                keepsake = stack;
            } else {
                tool = stack;
            }
        }

        Lineage lineage = ItemData.lineage(keepsake);
        ToolKind kind = ItemData.toolKind(keepsake);
        if (items != 2 || lineage.isEmpty() || kind == null || !kind.includes(tool) || !ItemData.lineage(tool).isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack heirloom = tool.copyWithCount(1);
        ItemData.setLineage(heirloom, lineage);
        return heirloom;
    }
}
