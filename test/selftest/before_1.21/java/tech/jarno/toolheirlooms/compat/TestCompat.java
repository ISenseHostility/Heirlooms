package tech.jarno.toolheirlooms.compat;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import tech.jarno.toolheirlooms.heirloom.Bonuses;
import tech.jarno.toolheirlooms.heirloom.HeirloomRecipe;
import tech.jarno.toolheirlooms.heirloom.Usage;

import java.util.List;
import java.util.UUID;

/** What the self-test does differently in other versions of Minecraft. */
public final class TestCompat {

    private TestCompat() {
    }

    public static ServerPlayer player(MinecraftServer server, ServerLevel level) {
        ServerPlayer player = new ServerPlayer(server, level, new GameProfile(UUID.randomUUID(), "tester"));
        player.connection = new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), player);
        return player;
    }

    public static <T extends LivingEntity> T create(EntityType<T> type, ServerLevel level) {
        return type.create(level);
    }

    public static void hurt(ServerLevel level, Entity mob, DamageSource source, float damage) {
        mob.hurt(source, damage);
    }

    /** The game adds this up in the middle of an attack, so a real hit has its own check. */
    public static float damage(ServerLevel level, ServerPlayer player, ItemStack weapon, LivingEntity mob, float damage) {
        return damage + Bonuses.damage(weapon, mob);
    }

    /** Uses up one durability. */
    public static void use(ItemStack tool, ServerPlayer player) {
        tool.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(InteractionHand.MAIN_HAND));
    }

    public static void enchant(ServerLevel level, ItemStack stack) {
        stack.enchant(Enchantments.BLOCK_EFFICIENCY, 5);
    }

    public static int enchantments(ItemStack stack) {
        return EnchantmentHelper.getEnchantments(stack).size();
    }

    public static ItemStack smithing(ServerLevel level, ItemStack... slots) {
        SimpleContainer table = new SimpleContainer(slots);
        return level.getRecipeManager().getRecipeFor(RecipeType.SMITHING, table, level).map(r -> r.assemble(table, level.registryAccess())).orElse(ItemStack.EMPTY);
    }

    /** What stays in the grid after crafting. */
    public static List<ItemStack> remaining(boolean retire, ItemStack... grid) {
        TransientCraftingContainer table = new TransientCraftingContainer(null, grid.length, 1, NonNullList.of(ItemStack.EMPTY, grid));
        return new HeirloomRecipe(Compat.id("test"), CraftingBookCategory.MISC, retire).getRemainingItems(table);
    }

    public static boolean hasAdvancement(ServerPlayer player, String name) {
        return player.getAdvancements().getOrStartProgress(player.level().getServer().getAdvancements().getAdvancement(Compat.id(name))).isDone();
    }

    public static ItemStack saveAndLoad(ServerLevel level, ItemStack stack) {
        return ItemStack.of(stack.save(new CompoundTag()));
    }

    /** In this version, nothing moves: a tool just keeps its data. */
    public static ItemStack updateWorld(ServerLevel level, ItemStack old, Usage since) {
        ItemStack updated = old.copy();
        if (!since.memories().isEmpty()) {
            ItemData.setUsage(updated, ItemData.usage(old).plus(since));
        }
        return saveAndLoad(level, updated);
    }

    public static ItemStack sendAndReceive(ServerLevel level, ItemStack stack) {
        return new FriendlyByteBuf(Unpooled.buffer()).writeItem(stack).readItem();
    }
}
