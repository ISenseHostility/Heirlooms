package tech.jarno.toolheirlooms.compat;

import com.google.gson.JsonElement;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

import tech.jarno.toolheirlooms.heirloom.HeirloomRecipe;
import tech.jarno.toolheirlooms.heirloom.Lineage;
import tech.jarno.toolheirlooms.heirloom.ToolKind;
import tech.jarno.toolheirlooms.heirloom.Usage;

import java.util.List;
import java.util.UUID;

/** What the self-test does differently in other versions of Minecraft. */
public final class TestCompat {

    private TestCompat() {
    }

    public static ServerPlayer player(MinecraftServer server, ServerLevel level) {
        GameProfile profile = new GameProfile(UUID.randomUUID(), "tester");
        ServerPlayer player = new ServerPlayer(server, level, profile, ClientInformation.createDefault());
        player.connection = new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), player, CommonListenerCookie.createInitial(profile, false));
        return player;
    }

    public static <T extends LivingEntity> T create(EntityType<T> type, ServerLevel level) {
        return type.create(level);
    }

    public static void hurt(ServerLevel level, Entity mob, DamageSource source, float damage) {
        mob.hurt(source, damage);
    }

    public static float damage(ServerLevel level, ServerPlayer player, ItemStack weapon, LivingEntity mob, float damage) {
        return EnchantmentHelper.modifyDamage(level, weapon, mob, level.damageSources().playerAttack(player), damage);
    }

    /** Uses up one durability. */
    public static void use(ItemStack tool, ServerPlayer player) {
        tool.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
    }

    public static void enchant(ServerLevel level, ItemStack stack) {
        stack.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY), 5);
    }

    public static int enchantments(ItemStack stack) {
        return EnchantmentHelper.getEnchantmentsForCrafting(stack).size();
    }

    public static ItemStack smithing(ServerLevel level, ItemStack template, ItemStack base, ItemStack addition) {
        SmithingRecipeInput table = new SmithingRecipeInput(template, base, addition);
        return level.getRecipeManager().getRecipeFor(RecipeType.SMITHING, table, level).map(r -> r.value().assemble(table, level.registryAccess())).orElse(ItemStack.EMPTY);
    }

    /** What stays in the grid after crafting. */
    public static List<ItemStack> remaining(boolean retire, ItemStack... grid) {
        return new HeirloomRecipe(CraftingBookCategory.MISC, retire).getRemainingItems(CraftingInput.of(grid.length, 1, List.of(grid)));
    }

    public static boolean hasAdvancement(ServerPlayer player, String name) {
        return player.getAdvancements().getOrStartProgress(player.level().getServer().getAdvancements().get(Compat.id(name))).isDone();
    }

    public static ItemStack saveAndLoad(ServerLevel level, ItemStack stack) {
        RegistryOps<JsonElement> ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        return ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, stack).getOrThrow()).getOrThrow();
    }

    /** What the game makes of a tool from Minecraft 1.20.1, if it was used like this after that with release 1 of the mod. */
    public static ItemStack updateWorld(ServerLevel level, ItemStack old, Usage since) {
        ItemStack updated = old.copy();
        CompoundTag data = new CompoundTag();
        move(updated, data, "toolheirlooms:usage", ItemData.USAGE, Usage.CODEC);
        move(updated, data, "toolheirlooms:lineage", ItemData.LINEAGE, Lineage.CODEC);
        move(updated, data, "toolheirlooms:tool_kind", ItemData.TOOL_KIND, ToolKind.CODEC);
        CustomData.set(DataComponents.CUSTOM_DATA, updated, data);
        if (!since.memories().isEmpty()) {
            ItemData.setUsage(updated, since);
        }
        return saveAndLoad(level, updated);
    }

    private static <T> void move(ItemStack stack, CompoundTag data, String key, DataComponentType<T> type, Codec<T> codec) {
        T value = stack.remove(type);
        if (value != null) {
            data.put(key, codec.encodeStart(NbtOps.INSTANCE, value).getOrThrow());
        }
    }

    public static ItemStack sendAndReceive(ServerLevel level, ItemStack stack) {
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        ItemStack.STREAM_CODEC.encode(buffer, stack);
        return ItemStack.STREAM_CODEC.decode(buffer);
    }
}
