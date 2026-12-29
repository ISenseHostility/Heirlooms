package tech.jarno.toolheirlooms.heirloom;

import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import tech.jarno.toolheirlooms.ModContent;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;

/**
 * Wears out tools on a real server and checks what they leave behind. servertest.py adds this class to a copy of the mod,
 * so it's never part of the released jars.
 */
public final class SelfTest {

    /** How many checks there are, so that one that silently stops running counts as a failure. Raise it with every new check. */
    private static final int CHECKS = 40;

    private static final BlockPos POS = new BlockPos(0, 150, 0);
    private static int ticks, passed, failed;

    private static ServerLevel level;
    private static ServerPlayer player;

    public static void tick(MinecraftServer server) {
        if (++ticks == 1) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    server.overworld().setChunkForced(x, z, true);
                }
            }
        }
        // Dropped items are only found once the chunks are ticking
        if (ticks == 60) {
            try {
                level = server.overworld();
                player = player(server);
                testMining();
                testCrafting();
                testKilling();
                testFarming();
                testGenerations();
                testSaving();
                check("number of checks", passed + failed + 1 == CHECKS, passed + failed + 1 + " of " + CHECKS);
            } catch (Throwable t) {
                check("no exceptions", false, t);
                t.printStackTrace(System.out);
            }
            System.out.println("[SELFTEST] DONE passed=" + passed + " failed=" + failed);
            server.halt(false);
        }
    }

    private static void check(String what, boolean ok, Object found) {
        if (ok) passed++; else failed++;
        System.out.println("[SELFTEST] " + (ok ? "ok   " : "FAIL ") + what + "  (" + found + ")");
    }

    // -------------------------------------------------------------------------------------------------------------- Tests

    private static void testMining() {
        ItemStack pickaxe = hold(new ItemStack(Items.IRON_PICKAXE));
        for (int i = 0; i < 3; i++) mine(Blocks.DEEPSLATE.defaultBlockState());
        mine(Blocks.STONE.defaultBlockState());
        check("counts mined blocks", used(pickaxe, Memory.of(Blocks.DEEPSLATE)) == 3 && used(pickaxe, Memory.of(Blocks.STONE)) == 1, usage(pickaxe));
        mine(Blocks.DIRT.defaultBlockState());
        check("doesn't count blocks for another tool", used(pickaxe, Memory.of(Blocks.DIRT)) == 0, usage(pickaxe));
        check("no keepsake while it's whole", keepsakes().isEmpty(), player.getMainHandItem());

        wearOut(pickaxe);
        mine(Blocks.DEEPSLATE.defaultBlockState());
        List<ItemStack> left = keepsakes();
        check("the pickaxe broke", player.getMainHandItem().isEmpty(), player.getMainHandItem());
        check("leaves one keepsake", left.size() == 1, left);
        ItemStack keepsake = left.getFirst();
        check("the keepsake remembers the favorite, the last block included", keepsake.get(ModContent.LINEAGE).equals(lineage(Memory.of(Blocks.DEEPSLATE), 4)),
                keepsake.get(ModContent.LINEAGE));
        check("the keepsake knows the tool", keepsake.get(ModContent.TOOL_KIND) == ToolKind.PICKAXE, keepsake.get(ModContent.TOOL_KIND));

        ItemStack plain = new ItemStack(Items.IRON_PICKAXE);
        ItemStack heirloom = heirloom(Items.IRON_PICKAXE, Memory.of(Blocks.DEEPSLATE));
        check("5% faster", near(speed(heirloom, Blocks.DEEPSLATE) / speed(plain, Blocks.DEEPSLATE), 1.05F), speed(heirloom, Blocks.DEEPSLATE));
        check("not faster on other blocks", speed(heirloom, Blocks.STONE) == speed(plain, Blocks.STONE), speed(heirloom, Blocks.STONE));
        enchant(plain);
        enchant(heirloom);
        check("5% faster with Efficiency too", near(speed(heirloom, Blocks.DEEPSLATE) / speed(plain, Blocks.DEEPSLATE), 1.05F), speed(heirloom, Blocks.DEEPSLATE));
        ItemStack twice = heirloom(Items.IRON_PICKAXE, Memory.of(Blocks.DEEPSLATE), Memory.of(Blocks.DEEPSLATE), Memory.of(Blocks.STONE));
        enchant(twice);
        check("the same memory twice adds up", near(speed(twice, Blocks.DEEPSLATE) / speed(plain, Blocks.DEEPSLATE), 1.1F), speed(twice, Blocks.DEEPSLATE));

        player.setGameMode(GameType.CREATIVE);
        pickaxe = hold(new ItemStack(Items.IRON_PICKAXE));
        mine(Blocks.STONE.defaultBlockState());
        player.setGameMode(GameType.SURVIVAL);
        check("doesn't count in creative", usage(pickaxe).memories().isEmpty(), usage(pickaxe));
    }

    private static void testCrafting() {
        ItemStack keepsake = keepsake(ToolKind.PICKAXE, Memory.of(Blocks.DEEPSLATE));
        ItemStack tool = new ItemStack(Items.DIAMOND_PICKAXE);
        enchant(tool);
        tool.setDamageValue(7);
        ItemStack result = craft(keepsake, tool);
        check("passes on to a new pickaxe", result.is(Items.DIAMOND_PICKAXE) && keepsake.get(ModContent.LINEAGE).equals(result.get(ModContent.LINEAGE))
                && result.get(ModContent.LINEAGE).generation() == 2, result.get(ModContent.LINEAGE));
        check("the pickaxe keeps its enchantments and damage", EnchantmentHelper.getEnchantmentsForCrafting(result).size() == 1
                && result.getDamageValue() == 7 && !result.has(ModContent.TOOL_KIND), result.getComponentsPatch());
        check("works the other way around", !craft(new ItemStack(Items.DIAMOND_PICKAXE), keepsake).isEmpty(), "");
        check("not on another tool", craft(keepsake, new ItemStack(Items.DIAMOND_AXE)).isEmpty(), "");
        check("not on an heirloom", craft(keepsake, result).isEmpty(), "");
        check("not on two tools", craft(keepsake, tool, tool).isEmpty(), "");
        check("not on two keepsakes", craft(keepsake, keepsake).isEmpty(), "");
        check("not from an empty keepsake", craft(new ItemStack(ModContent.keepsake()), tool).isEmpty(), "");

        SmithingRecipeInput smithing = new SmithingRecipeInput(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE), result, new ItemStack(Items.NETHERITE_INGOT));
        ItemStack netherite = level.recipeAccess().getRecipeFor(RecipeType.SMITHING, smithing, level).map(r -> r.value().assemble(smithing)).orElse(ItemStack.EMPTY);
        check("survives the netherite upgrade", netherite.is(Items.NETHERITE_PICKAXE) && result.get(ModContent.LINEAGE).equals(netherite.get(ModContent.LINEAGE)), netherite);
    }

    private static void testKilling() {
        ItemStack sword = hold(new ItemStack(Items.IRON_SWORD));
        mine(Blocks.COBWEB.defaultBlockState());
        attack(EntityTypes.ZOMBIE, 1);
        attack(EntityTypes.ZOMBIE, 1);
        attack(EntityTypes.SKELETON, 1);
        check("counts kills", used(sword, Memory.of(EntityTypes.ZOMBIE)) == 2 && used(sword, Memory.of(EntityTypes.SKELETON)) == 1
                && usage(sword).memories().size() == 2, usage(sword));
        attack(EntityTypes.ZOMBIE, 20);
        check("only counts kills, not hits", used(sword, Memory.of(EntityTypes.ZOMBIE)) == 2, usage(sword));
        wearOut(sword);
        attack(EntityTypes.ZOMBIE, 1);
        List<ItemStack> left = keepsakes();
        check("a sword breaks on a kill and leaves a keepsake", player.getMainHandItem().isEmpty() && left.size() == 1
                && left.getFirst().get(ModContent.LINEAGE).equals(lineage(Memory.of(EntityTypes.ZOMBIE), 3)), left);

        ItemStack heirloom = heirloom(Items.IRON_SWORD, Memory.of(EntityTypes.ZOMBIE));
        check("+0.5 damage", near(damage(heirloom, EntityTypes.ZOMBIE), 7.5F), damage(heirloom, EntityTypes.ZOMBIE));
        check("no extra damage to other mobs", near(damage(heirloom, EntityTypes.SKELETON), 7), damage(heirloom, EntityTypes.SKELETON));
        hold(new ItemStack(Items.IRON_SWORD));
        float before = attack(EntityTypes.COW, 20);
        hold(heirloom(Items.IRON_SWORD, Memory.of(EntityTypes.COW), Memory.of(EntityTypes.COW)));
        float after = attack(EntityTypes.COW, 20);
        check("a real hit does more damage", near(after - before, 1), before + " -> " + after);
    }

    private static void testFarming() {
        CropBlock wheat = (CropBlock) Blocks.WHEAT;
        ItemStack hoe = hold(new ItemStack(Items.IRON_HOE));
        mine(wheat.getStateForAge(3));
        check("doesn't count unripe wheat", usage(hoe).memories().isEmpty(), usage(hoe));
        mine(wheat.getStateForAge(7));
        check("counts ripe wheat", used(hoe, Memory.of(Blocks.WHEAT)) == 1, usage(hoe));

        ItemStack tilled = hold(new ItemStack(Items.IRON_HOE));
        wearOut(tilled);
        tilled.hurtAndBreak(1, player, InteractionHand.MAIN_HAND);
        check("nothing to remember, no keepsake", player.getMainHandItem().isEmpty() && keepsakes().isEmpty(), "");

        ItemStack heirloom = heirloom(Items.IRON_HOE, Memory.of(Blocks.WHEAT), Memory.of(Blocks.WHEAT));
        double extra = harvest(heirloom, wheat.getStateForAge(7), Items.WHEAT) - 1;
        check("20% extra wheat with two memories", extra > 0.17 && extra < 0.23, extra);
        check("no extra wheat without one", harvest(new ItemStack(Items.IRON_HOE), wheat.getStateForAge(7), Items.WHEAT) == 1, "");
        check("nothing extra from unripe wheat", harvest(heirloom, wheat.getStateForAge(3), Items.WHEAT_SEEDS) == 1, "");
    }

    private static void testGenerations() {
        ItemStack tool = new ItemStack(Items.IRON_SHOVEL);
        StringBuilder generations = new StringBuilder();
        Block[] blocks = {Blocks.DIRT, Blocks.SAND, Blocks.GRAVEL, Blocks.CLAY, Blocks.SAND, Blocks.SNOW_BLOCK};
        for (Block block : blocks) {
            hold(tool);
            wearOut(tool);
            mine(block.defaultBlockState());
            tool = craft(keepsakes().getFirst(), new ItemStack(Items.IRON_SHOVEL));
            generations.append(tool.get(ModContent.LINEAGE).generation());
        }
        check("stops at five generations", generations.toString().equals("234555"), generations);
        List<Identifier> remembered = tool.get(ModContent.LINEAGE).memories().stream().map(Memory::id).toList();
        check("forgets the oldest", remembered.equals(List.of(key(Blocks.GRAVEL), key(Blocks.CLAY), key(Blocks.SAND), key(Blocks.SNOW_BLOCK))), remembered);
        hold(tool);
        wearOut(tool);
        tool.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        check("an unused heirloom gives its memories back", tool.isEmpty() && keepsakes().getFirst().get(ModContent.LINEAGE).memories().size() == 4, "");
    }

    private static void testSaving() {
        ItemStack tool = heirloom(Items.IRON_PICKAXE, Memory.of(Blocks.DEEPSLATE), new Memory(Memory.Subject.BLOCK, Identifier.parse("gone:ore"), 5));
        tool.set(ModContent.USAGE, Usage.NONE.with(Memory.of(EntityTypes.ZOMBIE)));
        RegistryOps<com.google.gson.JsonElement> ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        ItemStack loaded = ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, tool).getOrThrow()).getOrThrow();
        check("saves and loads, blocks from removed mods too", ItemStack.matches(tool, loaded), ItemStack.CODEC.encodeStart(ops, tool).getOrThrow());
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        ItemStack keepsake = keepsake(ToolKind.SPEAR, Memory.of(EntityTypes.ZOMBIE));
        ItemStack.STREAM_CODEC.encode(buffer, tool);
        ItemStack.STREAM_CODEC.encode(buffer, keepsake);
        check("reaches the player", ItemStack.matches(tool, ItemStack.STREAM_CODEC.decode(buffer)) && ItemStack.matches(keepsake, ItemStack.STREAM_CODEC.decode(buffer)), "");

        Usage usage = Usage.NONE;
        Memory favorite = Memory.of(Blocks.STONE);
        for (int i = 0; i < 100; i++) {
            usage = usage.with(favorite).with(new Memory(Memory.Subject.BLOCK, Identifier.parse("test:block" + i), 1));
        }
        check("the list stays short and keeps the favorite", usage.memories().size() == 16 && usage.favorite().orElseThrow().count() == 100, usage.memories().size());
    }

    // ------------------------------------------------------------------------------------------------------------ Helpers

    private static ServerPlayer player(MinecraftServer server) {
        GameProfile profile = new GameProfile(UUID.randomUUID(), "tester");
        ServerPlayer player = new ServerPlayer(server, level, profile, ClientInformation.createDefault());
        player.connection = new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), player, CommonListenerCookie.createInitial(profile, false));
        player.setPos(POS.getX() + 0.5, POS.getY() + 2, POS.getZ() + 0.5);
        player.setGameMode(GameType.SURVIVAL);
        player.setOnGround(true);
        return player;
    }

    private static ItemStack hold(ItemStack stack) {
        // The game only applies a sword's damage in the player's next tick, and only if it isn't the same as the last one
        for (ItemStack next : List.of(ItemStack.EMPTY, stack)) {
            player.setItemInHand(InteractionHand.MAIN_HAND, next);
            reflect(() -> {
                Method update = LivingEntity.class.getDeclaredMethod("detectEquipmentUpdates");
                update.setAccessible(true);
                update.invoke(player);
            });
        }
        return stack;
    }

    private interface Reflection {
        void run() throws ReflectiveOperationException;
    }

    private static void reflect(Reflection code) {
        try {
            code.run();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void mine(BlockState state) {
        level.setBlock(POS.below(), Blocks.FARMLAND.defaultBlockState(), 2);
        level.setBlock(POS, state, 2 | 16);
        player.gameMode.destroyBlock(POS);
    }

    /** One use before it breaks. */
    private static void wearOut(ItemStack tool) {
        tool.setDamageValue(tool.getMaxDamage() - 1);
    }

    /** Hits a new mob at full strength. Returns the damage. */
    private static float attack(EntityType<? extends LivingEntity> type, float health) {
        LivingEntity mob = type.create(level, EntitySpawnReason.COMMAND);
        mob.setPos(player.position().add(1, 0, 0));
        mob.setHealth(health);
        level.addFreshEntity(mob);
        float before = mob.getHealth();
        reflect(() -> {
            Field ticker = LivingEntity.class.getDeclaredField("attackStrengthTicker");
            ticker.setAccessible(true);
            ticker.setInt(player, 1000);
        });
        player.attack(mob);
        float damage = before - mob.getHealth();
        mob.discard();
        return damage;
    }

    private static float damage(ItemStack weapon, EntityType<? extends LivingEntity> type) {
        LivingEntity mob = type.create(level, EntitySpawnReason.COMMAND);
        DamageSource source = level.damageSources().playerAttack(player);
        return EnchantmentHelper.modifyDamage(level, weapon, mob, source, 7);
    }

    private static float speed(ItemStack tool, Block block) {
        hold(tool);
        return block.defaultBlockState().getDestroyProgress(player, level, POS);
    }

    /** How much of the item one harvest gives on average. */
    private static double harvest(ItemStack hoe, BlockState state, Item item) {
        int count = 0, times = 5000;
        for (int i = 0; i < times; i++) {
            for (ItemStack drop : Block.getDrops(state, level, POS, null, player, hoe)) {
                if (drop.is(item)) count += drop.getCount();
            }
        }
        return (double) count / times;
    }

    private static ItemStack craft(ItemStack... ingredients) {
        CraftingMenu table = new CraftingMenu(1, player.getInventory(), ContainerLevelAccess.create(level, POS));
        for (int i = 0; i < ingredients.length; i++) table.getSlot(1 + 2 * i).set(ingredients[i].copy());
        return table.getSlot(0).getItem().copy();
    }

    /** Takes the keepsakes off the ground. */
    private static List<ItemStack> keepsakes() {
        List<ItemEntity> found = level.getEntitiesOfClass(ItemEntity.class, new AABB(POS).inflate(8), e -> e.getItem().is(ModContent.keepsake()));
        List<ItemStack> stacks = found.stream().map(ItemEntity::getItem).toList();
        found.forEach(ItemEntity::discard);
        return stacks;
    }

    private static ItemStack heirloom(Item item, Memory... memories) {
        ItemStack stack = new ItemStack(item);
        stack.set(ModContent.LINEAGE, new Lineage(List.of(memories)));
        return stack;
    }

    private static ItemStack keepsake(ToolKind kind, Memory... memories) {
        ItemStack stack = heirloom(ModContent.keepsake(), memories);
        stack.set(ModContent.TOOL_KIND, kind);
        return stack;
    }

    private static Lineage lineage(Memory memory, int count) {
        return Lineage.NONE.with(new Memory(memory.subject(), memory.id(), count));
    }

    private static void enchant(ItemStack stack) {
        stack.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY), 5);
    }

    private static Usage usage(ItemStack stack) {
        return stack.getOrDefault(ModContent.USAGE, Usage.NONE);
    }

    private static int used(ItemStack stack, Memory subject) {
        return usage(stack).memories().stream().filter(subject::isAbout).mapToInt(Memory::count).sum();
    }

    private static Identifier key(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block);
    }

    private static boolean near(float a, float b) {
        return Math.abs(a - b) < 0.001F;
    }
}
