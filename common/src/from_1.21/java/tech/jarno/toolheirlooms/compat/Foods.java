package tech.jarno.toolheirlooms.compat;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;

public final class Foods {

    private Foods() {
    }

    public static boolean isFood(Item item) {
        return item.components().has(DataComponents.FOOD);
    }
}
