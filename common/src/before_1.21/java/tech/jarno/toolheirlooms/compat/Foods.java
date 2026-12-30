package tech.jarno.toolheirlooms.compat;

import net.minecraft.world.item.Item;

public final class Foods {

    private Foods() {
    }

    public static boolean isFood(Item item) {
        return item.isEdible();
    }
}
