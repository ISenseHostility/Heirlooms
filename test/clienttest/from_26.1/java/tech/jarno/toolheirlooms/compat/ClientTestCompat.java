package tech.jarno.toolheirlooms.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.multiplayer.ClientAdvancements;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Unit;
import net.minecraft.server.level.ServerPlayer;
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

    public static void rename(ItemStack stack, String name) {
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
    }

    public static void unbreakable(ItemStack stack) {
        stack.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
    }

    public static boolean hasAdvancement(ServerPlayer player, String name) {
        return player.getAdvancements().getOrStartProgress(player.level().getServer().getAdvancements().get(Compat.id(name))).isDone();
    }

    public static void openAdvancements(Minecraft game) {
        ClientTestGui.open(game, new AdvancementsScreen(game.player.connection.getAdvancements()));
    }

    /** In the open screen with the advancements. */
    public static void showOwnTab(Minecraft game) {
        ClientAdvancements advancements = game.player.connection.getAdvancements();
        advancements.setSelectedTab(advancements.get(Compat.id("keepsake")), true);
    }

    /** Null in versions without spears. */
    public static Item spear() {
        return Items.IRON_SPEAR;
    }
}
