package tech.jarno.toolheirlooms.compat;

import net.minecraft.world.item.Item;
import tech.jarno.toolheirlooms.heirloom.ToolKind;

public final class ToolClasses {

    private ToolClasses() {
    }

    /** Tools have to be in Minecraft's item tags since 1.21, or they can't be enchanted. So the tags are enough. */
    public static boolean matches(Item item, ToolKind kind) {
        return false;
    }
}
