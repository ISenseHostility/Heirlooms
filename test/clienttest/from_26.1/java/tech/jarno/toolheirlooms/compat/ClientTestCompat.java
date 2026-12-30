package tech.jarno.toolheirlooms.compat;

import net.minecraft.client.Minecraft;

import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Unit;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** What the client test does differently in other versions of Minecraft. */
public final class ClientTestCompat {

    private ClientTestCompat() {
    }

    /** Clicks a slot in the open screen, or shift-clicks it. */
    public static void click(Minecraft game, int slot, boolean shift) {
        game.gameMode.handleContainerInput(game.player.containerMenu.containerId, slot, 0, shift ? ContainerInput.QUICK_MOVE : ContainerInput.PICKUP, game.player);
    }

    public static void unbreakable(ItemStack stack) {
        stack.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
    }

    /** Null in versions without spears. */
    public static Item spear() {
        return Items.IRON_SPEAR;
    }
}
