package tech.jarno.toolheirlooms.compat;

import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import tech.jarno.toolheirlooms.heirloom.ToolKind;

public final class ToolClasses {

    private ToolClasses() {
    }

    /** Many mods for this version don't put their tools in Minecraft's item tags, because enchanting doesn't use them yet. */
    public static boolean matches(Item item, ToolKind kind) {
        return switch (kind) {
            case PICKAXE -> item instanceof PickaxeItem;
            case AXE -> item instanceof AxeItem;
            case SHOVEL -> item instanceof ShovelItem;
            case HOE -> item instanceof HoeItem;
            case SWORD -> item instanceof SwordItem;
            case SPEAR -> false;
        };
    }
}
