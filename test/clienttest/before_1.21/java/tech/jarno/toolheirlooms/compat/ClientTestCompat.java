package tech.jarno.toolheirlooms.compat;

import net.minecraft.client.Minecraft;

import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** What the client test does differently in other versions of Minecraft. */
public final class ClientTestCompat {

    private ClientTestCompat() {
    }

    /** Clicks a slot in the open screen, or shift-clicks it. */
    public static void click(Minecraft game, int slot, boolean shift) {
        game.gameMode.handleInventoryMouseClick(game.player.containerMenu.containerId, slot, 0, shift ? ClickType.QUICK_MOVE : ClickType.PICKUP, game.player);
    }

    public static void unbreakable(ItemStack stack) {
        stack.getOrCreateTag().putBoolean("Unbreakable", true);
    }

    /** Null in versions without spears. */
    public static Item spear() {
        return null;
    }
}
