package tech.jarno.toolheirlooms.heirloom;

import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import tech.jarno.toolheirlooms.ModContent;
import tech.jarno.toolheirlooms.compat.Compat;
import tech.jarno.toolheirlooms.compat.ItemData;
import tech.jarno.toolheirlooms.compat.TestCompat;
import tech.jarno.toolheirlooms.mixin.SelfTestAccess;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Wears out tools on a real server and checks what they leave behind. servertest.py adds this class to a copy of the mod,
 * so it's never part of the released jars.
 */
public final class SelfTest {

    /** How many checks there are, so that one that silently stops running counts as a failure. Raise it with every new check. */
    private static final int CHECKS = 73;

    private static final BlockPos POS = new BlockPos(0, 150, 0);
    private static final EntityType<? extends LivingEntity> ZOMBIE = mob("zombie"), SKELETON = mob("skeleton"), COW = mob("cow");
    private static final List<String> RESULTS = new ArrayList<>();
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
                player = TestCompat.player(server, level);
                player.setPos(POS.getX() + 0.5, POS.getY() + 2, POS.getZ() + 0.5);
                player.setGameMode(GameType.SURVIVAL);
                player.setOnGround(true);
                testMining();
                testDropping();
                testCrafting();
                testRetiring();
                testKilling();
                testFarming();
                testGenerations();
                testNames();
                testSaving();
                testRenaming();
                testAdvancements();
                check("number of checks", passed + failed + 1 == CHECKS, passed + failed + 1 + " of " + CHECKS);
            } catch (Throwable t) {
                check("no exceptions", false, t);
                t.printStackTrace(System.out);
            }
            report("DONE passed=" + passed + " failed=" + failed);
            try {
                Files.write(Path.of("selftest.log"), RESULTS);
            } catch (IOException e) {
                e.printStackTrace(System.out);
            }
            server.halt(false);
        }
    }

    private static void check(String what, boolean ok, Object found) {
        if (ok) passed++; else failed++;
        report((ok ? "ok   " : "FAIL ") + what + "  (" + found + ")");
    }

    private static void report(String line) {
        RESULTS.add(line);
        System.out.println("[SELFTEST] " + line);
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
        ItemStack keepsake = left.get(0);
        check("the keepsake remembers the favorite, the last block included", ItemData.lineage(keepsake).equals(lineage(Memory.of(Blocks.DEEPSLATE), 4)),
                ItemData.lineage(keepsake));
        check("the keepsake knows the tool", ItemData.toolKind(keepsake) == ToolKind.PICKAXE, ItemData.toolKind(keepsake));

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

    private static void testDropping() {
        ItemStack stick = new ItemStack(Items.STICK);
        ItemEntity burning = new ItemEntity(level, player.getX(), player.getY(), player.getZ(), stick);
        ItemEntity keepsake = dropKeepsake();
        TestCompat.hurt(level, burning, level.damageSources().lava(), 100);
        TestCompat.hurt(level, keepsake, level.damageSources().lava(), 100);
        check("a keepsake doesn't burn", burning.isRemoved() && !keepsake.isRemoved(), keepsake);
        ItemEntity old = new ItemEntity(level, player.getX(), player.getY(), player.getZ(), stick);
        for (int i = 0; i < 6100; i++) {
            if (!old.isRemoved()) old.tick();
            if (!keepsake.isRemoved()) keepsake.tick();
        }
        check("a keepsake waits until someone picks it up", old.isRemoved() && !keepsake.isRemoved(), keepsake.getAge());
        keepsake.discard();
    }

    private static ItemEntity dropKeepsake() {
        ItemStack pickaxe = hold(new ItemStack(Items.IRON_PICKAXE));
        wearOut(pickaxe);
        mine(Blocks.STONE.defaultBlockState());
        return droppedKeepsakes().get(0);
    }

    private static void testCrafting() {
        ItemStack keepsake = keepsake(ToolKind.PICKAXE, Memory.of(Blocks.DEEPSLATE));
        ItemStack tool = new ItemStack(Items.DIAMOND_PICKAXE);
        enchant(tool);
        tool.setDamageValue(7);
        ItemStack result = craft(keepsake, tool);
        check("passes on to a new pickaxe", result.is(Items.DIAMOND_PICKAXE) && ItemData.lineage(keepsake).equals(ItemData.lineage(result))
                && ItemData.lineage(result).generation() == 2, ItemData.lineage(result));
        check("the pickaxe keeps its enchantments and damage", TestCompat.enchantments(result) == 1
                && result.getDamageValue() == 7 && ItemData.toolKind(result) == null, result);
        check("works the other way around", !craft(new ItemStack(Items.DIAMOND_PICKAXE), keepsake).isEmpty(), "");
        check("not on another tool", craft(keepsake, new ItemStack(Items.DIAMOND_AXE)).isEmpty(), "");
        check("not on an heirloom", craft(keepsake, result).isEmpty(), "");
        check("not on two tools", craft(keepsake, tool, tool).isEmpty(), "");
        check("not on two keepsakes", craft(keepsake, keepsake).isEmpty(), "");
        check("not from an empty keepsake", craft(new ItemStack(ModContent.keepsake()), tool).isEmpty(), "");

        // Stands in for a tool from another mod that comes back after crafting, because the game itself has none
        List<ItemStack> remaining = TestCompat.remaining(false, keepsake, new ItemStack(Items.LAVA_BUCKET));
        check("nothing stays behind in the grid", remaining.size() == 2 && remaining.stream().allMatch(ItemStack::isEmpty), remaining);

        ItemStack netherite = TestCompat.smithing(level, new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE), result, new ItemStack(Items.NETHERITE_INGOT));
        check("survives the netherite upgrade", netherite.is(Items.NETHERITE_PICKAXE) && ItemData.lineage(result).equals(ItemData.lineage(netherite)), netherite);
    }

    private static void testRetiring() {
        int uses = new ItemStack(Items.IRON_PICKAXE).getMaxDamage();
        ItemStack tool = heirloom(Items.IRON_PICKAXE, Memory.of(Blocks.STONE));
        ItemData.setUsage(tool, used(Blocks.DEEPSLATE, uses - 11, Blocks.STONE, 10));
        check("a tool can't retire before it has done enough", craft(tool).isEmpty() && !tooltip(tool).contains("toolheirlooms.retire"), tooltip(tool));
        hold(tool);
        mine(Blocks.DEEPSLATE.defaultBlockState());
        check("the tooltip says when it can", tooltip(tool).equals(List.of("toolheirlooms.mostly_used", "toolheirlooms.retire")), tooltip(tool));

        CraftingMenu table = new CraftingMenu(1, player.getInventory(), ContainerLevelAccess.create(level, POS));
        table.getSlot(5).set(tool.copy());
        ItemStack keepsake = table.getSlot(0).remove(1);
        table.getSlot(0).onTake(player, keepsake);
        check("a retired tool becomes a keepsake with all its memories", keepsake.is(ModContent.keepsake()) && keepsake.getCount() == 1
                && ItemData.toolKind(keepsake) == ToolKind.PICKAXE && ItemData.usage(keepsake).memories().isEmpty() && ItemData.lineage(keepsake).equals(
                Lineage.NONE.with(Memory.of(Blocks.STONE)).with(new Memory(Memory.Subject.BLOCK, key(Blocks.DEEPSLATE), uses - 10))), ItemData.lineage(keepsake));
        check("and is gone", table.getSlot(5).getItem().isEmpty() && table.getSlot(0).getItem().isEmpty(), table.getSlot(5).getItem());
        wearOut(tool);
        hold(tool);
        TestCompat.use(tool, player);
        List<ItemStack> broken = keepsakes();
        check("it gives the same as when it breaks", broken.size() == 1 && ItemStack.matches(broken.get(0), keepsake), broken);
        ItemStack heirloom = craft(keepsake, new ItemStack(Items.IRON_PICKAXE));
        check("the next tool inherits from it, and starts over", ItemData.lineage(heirloom).equals(ItemData.lineage(keepsake)) && craft(heirloom).isEmpty(), heirloom);

        ItemStack ready = new ItemStack(Items.IRON_PICKAXE);
        ItemData.setUsage(ready, used(Blocks.DEEPSLATE, uses, Blocks.STONE, 1));
        ItemStack two = craft(ready, ready);
        check("two tools at once are only repaired", two.is(Items.IRON_PICKAXE) && ItemData.lineage(two).isEmpty() && usage(two).memories().isEmpty(), two);
        check("nothing happens with something else in the grid", craft(ready, new ItemStack(Items.STICK)).isEmpty(), "");
        check("a keepsake can't retire", craft(keepsake).isEmpty(), "");
        check("only tools can retire", craft(with(Items.ELYTRA, used(Blocks.STONE, 5000, Blocks.DIRT, 1))).isEmpty()
                && craft(with(Items.STICK, used(Blocks.STONE, 5000, Blocks.DIRT, 1))).isEmpty(), "");
        // A tool from another mod that comes back after crafting, like in testCrafting
        List<ItemStack> remaining = TestCompat.remaining(true, new ItemStack(Items.LAVA_BUCKET));
        check("a retired tool doesn't stay behind in the grid", remaining.size() == 1 && remaining.get(0).isEmpty(), remaining);

        // Harvesting doesn't wear out a hoe, so this is the only way for one that does nothing else
        ItemStack hoe = hold(new ItemStack(Items.WOODEN_HOE));
        for (int i = 0; i < hoe.getMaxDamage(); i++) mine(((CropBlock) Blocks.WHEAT).getStateForAge(7));
        check("a hoe can retire after enough harvests", hoe.getDamageValue() == 0 && ItemData.lineage(craft(hoe)).equals(lineage(Memory.of(Blocks.WHEAT), hoe.getMaxDamage())), craft(hoe));
    }

    private static ItemStack with(Item item, Usage usage) {
        ItemStack stack = new ItemStack(item);
        ItemData.setUsage(stack, usage);
        return stack;
    }

    private static Usage used(Block most, int count, Block other, int otherCount) {
        return new Usage(List.of(new Memory(Memory.Subject.BLOCK, key(most), count), new Memory(Memory.Subject.BLOCK, key(other), otherCount)));
    }

    /** The names of the texts about what a tool was used on. Not every server knows the texts themselves. */
    private static List<String> tooltip(ItemStack stack) {
        List<Component> lines = new ArrayList<>();
        Tooltips.addUsage(stack, lines::add);
        return lines.stream().map(line -> line.getContents() instanceof TranslatableContents text ? text.getKey() : line.getString()).toList();
    }

    private static void testKilling() {
        ItemStack sword = hold(new ItemStack(Items.IRON_SWORD));
        mine(Blocks.COBWEB.defaultBlockState());
        attack(ZOMBIE, 1);
        attack(ZOMBIE, 1);
        attack(SKELETON, 1);
        check("counts kills", used(sword, Memory.of(ZOMBIE)) == 2 && used(sword, Memory.of(SKELETON)) == 1
                && usage(sword).memories().size() == 2, usage(sword));
        attack(ZOMBIE, 20);
        check("only counts kills, not hits", used(sword, Memory.of(ZOMBIE)) == 2, usage(sword));
        LivingEntity pricked = spawn(ZOMBIE, 1);
        TestCompat.hurt(level, pricked, level.damageSources().thorns(player), 5);
        check("doesn't count what Thorns kills", pricked.isDeadOrDying() && used(sword, Memory.of(ZOMBIE)) == 2, usage(sword));
        pricked.discard();
        wearOut(sword);
        attack(ZOMBIE, 1);
        List<ItemStack> left = keepsakes();
        check("a sword breaks on a kill and leaves a keepsake", player.getMainHandItem().isEmpty() && left.size() == 1
                && ItemData.lineage(left.get(0)).equals(lineage(Memory.of(ZOMBIE), 3)), left);

        ItemStack heirloom = heirloom(Items.IRON_SWORD, Memory.of(ZOMBIE));
        check("+0.5 damage", near(damage(heirloom, ZOMBIE), 7.5F), damage(heirloom, ZOMBIE));
        check("no extra damage to other mobs", near(damage(heirloom, SKELETON), 7), damage(heirloom, SKELETON));
        hold(new ItemStack(Items.IRON_SWORD));
        float before = attack(COW, 20);
        hold(heirloom(Items.IRON_SWORD, Memory.of(COW), Memory.of(COW)));
        float after = attack(COW, 20);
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
        TestCompat.use(tilled, player);
        check("nothing to remember, no keepsake", player.getMainHandItem().isEmpty() && keepsakes().isEmpty(), "");

        ItemStack heirloom = heirloom(Items.IRON_HOE, Memory.of(Blocks.WHEAT), Memory.of(Blocks.WHEAT));
        double extra = harvest(heirloom, wheat.getStateForAge(7), Items.WHEAT) - 1;
        check("20% extra wheat with two memories", extra > 0.17 && extra < 0.23, extra);
        check("no extra wheat without one", harvest(new ItemStack(Items.IRON_HOE), wheat.getStateForAge(7), Items.WHEAT) == 1, "");
        ItemStack potatoes = heirloom(Items.IRON_HOE, Memory.of(Blocks.POTATOES), Memory.of(Blocks.POTATOES));
        BlockState ripe = ((CropBlock) Blocks.POTATOES).getStateForAge(7);
        int potato = 0, poisonous = 0;
        for (int i = 0; i < 1000; i++) {
            for (ItemStack drop : Bonuses.harvest(potatoes, ripe, level, List.of(new ItemStack(Items.POTATO), new ItemStack(Items.POISONOUS_POTATO)))) {
                if (drop.is(Items.POTATO)) potato++; else poisonous++;
            }
        }
        check("the extra potato is never a poisonous one", potato > 1100 && poisonous == 1000, potato + " and " + poisonous);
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
            tool = craft(keepsakes().get(0), new ItemStack(Items.IRON_SHOVEL));
            generations.append(ItemData.lineage(tool).generation());
        }
        check("stops at five generations", generations.toString().equals("234555"), generations);
        List<String> remembered = ItemData.lineage(tool).memories().stream().map(Memory::id).toList();
        check("forgets the oldest", remembered.equals(List.of(key(Blocks.GRAVEL), key(Blocks.CLAY), key(Blocks.SAND), key(Blocks.SNOW_BLOCK))), remembered);
        hold(tool);
        wearOut(tool);
        TestCompat.use(tool, player);
        check("an unused heirloom gives its memories back", tool.isEmpty() && ItemData.lineage(keepsakes().get(0)).memories().size() == 4, "");
    }

    private static void testNames() {
        ItemStack pickaxe = rename(new ItemStack(Items.IRON_PICKAXE), "Old Faithful");
        ItemStack keepsake = wearOutOn(pickaxe, Blocks.STONE);
        List<Memory> memories = ItemData.lineage(keepsake).memories();
        check("a keepsake remembers the name from an anvil", memories.equals(List.of(Memory.of(Blocks.STONE).ofTool("Old Faithful"))), memories);
        ItemStack heirloom = craft(keepsake, new ItemStack(Items.IRON_PICKAXE));
        check("the next tool doesn't get the name itself", ItemData.customName(heirloom).isEmpty() && ItemData.lineage(heirloom).equals(ItemData.lineage(keepsake)), heirloom);
        memories = ItemData.lineage(wearOutOn(heirloom, Blocks.STONE)).memories();
        check("the family keeps the name, and a tool without one adds none", memories.size() == 2 && memories.get(0).toolName().equals(Optional.of("Old Faithful"))
                && memories.get(1).toolName().isEmpty(), memories);
        ItemStack both = heirloom(Items.IRON_PICKAXE, memories.toArray(Memory[]::new));
        check("memories with and without a name add up", near(speed(both, Blocks.STONE) / speed(new ItemStack(Items.IRON_PICKAXE), Blocks.STONE), 1.1F), speed(both, Blocks.STONE));
        String cut = Memory.of(Blocks.STONE).ofTool("\uD83D\uDE00".repeat(60)).toolName().orElseThrow();
        check("a very long name is cut off", cut.equals("\uD83D\uDE00".repeat(50)), cut.length());
        String plain = Memory.CODEC.encodeStart(JsonOps.INSTANCE, new Memory(Memory.Subject.BLOCK, "minecraft:stone", 3)).result().orElseThrow().toString();
        check("without a name, it's saved like in the first releases", plain.equals("{\"subject\":\"block\",\"id\":\"minecraft:stone\",\"count\":3}"), plain);
        // Not every server knows the texts, so the client test looks at those
        List<Component> lines = new ArrayList<>();
        Tooltips.addLineage(keepsake, lines::add);
        check("the tooltip has the name", lines.get(0).getContents() instanceof TranslatableContents text && text.getKey().equals("toolheirlooms.remembers.named")
                && text.getArgs()[2] instanceof Component name && name.getString().equals("Old Faithful"), lines);
    }

    private static ItemStack rename(ItemStack stack, String name) {
        AnvilMenu anvil = new AnvilMenu(1, player.getInventory(), ContainerLevelAccess.create(level, POS));
        anvil.getSlot(0).set(stack);
        anvil.setItemName(name);
        return anvil.getSlot(2).getItem().copy();
    }

    /** Breaks the tool on this block and returns its keepsake. */
    private static ItemStack wearOutOn(ItemStack tool, Block block) {
        hold(tool);
        wearOut(tool);
        mine(block.defaultBlockState());
        return keepsakes().get(0);
    }

    private static void testSaving() {
        ItemStack tool = heirloom(Items.IRON_PICKAXE, Memory.of(Blocks.DEEPSLATE).ofTool("Old Faithful"), new Memory(Memory.Subject.BLOCK, "gone:ore", 5));
        ItemData.setUsage(tool, Usage.NONE.with(Memory.of(ZOMBIE)));
        ItemStack loaded = TestCompat.saveAndLoad(level, tool);
        check("saves and loads, blocks from removed mods too", ItemStack.matches(tool, loaded), loaded);
        ItemStack keepsake = keepsake(ToolKind.SPEAR, Memory.of(ZOMBIE).ofTool("Zombie \"Poker\" ü"));
        check("reaches the player", ItemStack.matches(tool, TestCompat.sendAndReceive(level, tool)) && ItemStack.matches(keepsake, TestCompat.sendAndReceive(level, keepsake)), "");

        check("finds the memories of a world from 1.20.1", ItemStack.matches(tool, TestCompat.updateWorld(level, tool, Usage.NONE))
                && ItemStack.matches(keepsake, TestCompat.updateWorld(level, keepsake, Usage.NONE)), TestCompat.updateWorld(level, tool, Usage.NONE));
        ItemStack used = TestCompat.updateWorld(level, tool, Usage.NONE.with(Memory.of(ZOMBIE)).with(Memory.of(ZOMBIE)).with(Memory.of(COW)));
        check("adds up what a tool did before and after that", used(used, Memory.of(ZOMBIE)) == 3 && used(used, Memory.of(COW)) == 1
                && ItemData.lineage(used).equals(ItemData.lineage(tool)), usage(used));

        Usage usage = Usage.NONE;
        Memory favorite = Memory.of(Blocks.STONE);
        for (int i = 0; i < 100; i++) {
            usage = usage.with(favorite).with(new Memory(Memory.Subject.BLOCK, "test:block" + i, 1));
        }
        check("the list stays short and keeps the favorite", usage.memories().size() == 16 && usage.favorite().orElseThrow().count() == 100, usage.memories().size());
    }

    /** Chains got another id after Minecraft 1.21.1. */
    private static void testRenaming() {
        Block chain = Compat.block("minecraft:iron_chain").or(() -> Compat.block("minecraft:chain")).orElseThrow();
        boolean renamed = key(chain).equals("minecraft:iron_chain");
        ItemStack tool = heirloom(Items.IRON_PICKAXE, new Memory(Memory.Subject.BLOCK, "minecraft:chain", 40));
        ItemData.setUsage(tool, new Usage(List.of(new Memory(Memory.Subject.BLOCK, "minecraft:chain", 3), Memory.of(Blocks.STONE),
                new Memory(Memory.Subject.BLOCK, "minecraft:iron_chain", 2))));
        ItemStack loaded = TestCompat.saveAndLoad(level, tool);
        check("remembers a block that has a new name", ItemData.lineage(loaded).equals(lineage(Memory.of(chain), 40)), ItemData.lineage(loaded));
        check("and is still faster on it", near(speed(loaded, chain) / speed(new ItemStack(Items.IRON_PICKAXE), chain), 1.05F), speed(loaded, chain));
        check("adds up the old and the new name", used(loaded, Memory.of(chain)) == (renamed ? 5 : 3) && used(loaded, Memory.of(Blocks.STONE)) == 1
                && usage(loaded).memories().size() == (renamed ? 2 : 3), usage(loaded));
    }

    private static void testAdvancements() {
        check("no advancements yet", advancements().isEmpty(), advancements());
        Memory a = Memory.of(Blocks.STONE), b = Memory.of(Blocks.DEEPSLATE);
        takeHeirloom(a);
        check("an advancement for the first heirloom", advancements().equals(List.of("heirloom")), advancements());
        takeHeirloom(a, a, b, a);
        check("one for the 5th generation", advancements().equals(List.of("heirloom", "fifth_generation")), advancements());
        takeHeirloom(a, a, a, a);
        check("and one for four memories of the same thing", advancements().size() == 3, advancements());
        // The one for the first keepsake comes from the game itself, so the client test looks at that one
    }

    /** Crafts it and takes it out of the crafting table, like a player does. */
    private static void takeHeirloom(Memory... memories) {
        CraftingMenu table = new CraftingMenu(1, player.getInventory(), ContainerLevelAccess.create(level, POS));
        table.getSlot(1).set(keepsake(ToolKind.PICKAXE, memories));
        table.getSlot(2).set(new ItemStack(Items.IRON_PICKAXE));
        table.getSlot(0).onTake(player, table.getSlot(0).remove(1));
    }

    private static List<String> advancements() {
        return List.of("heirloom", "fifth_generation", "same_memories").stream().filter(name -> TestCompat.hasAdvancement(player, name)).toList();
    }

    // ------------------------------------------------------------------------------------------------------------ Helpers

    /** By id, because the class with all the mobs isn't the same in every version. */
    @SuppressWarnings("unchecked")
    private static EntityType<? extends LivingEntity> mob(String id) {
        return (EntityType<? extends LivingEntity>) Compat.mob("minecraft:" + id).orElseThrow();
    }

    private static ItemStack hold(ItemStack stack) {
        // The game only applies a sword's damage in the player's next tick, and only if it isn't the same as the last one
        for (ItemStack next : List.of(ItemStack.EMPTY, stack)) {
            player.setItemInHand(InteractionHand.MAIN_HAND, next);
            ((SelfTestAccess) player).toolheirlooms$updateEquipment();
        }
        return stack;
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

    private static LivingEntity spawn(EntityType<? extends LivingEntity> type, float health) {
        LivingEntity mob = TestCompat.create(type, level);
        mob.setPos(player.position().add(1, 0, 0));
        mob.setHealth(health);
        level.addFreshEntity(mob);
        return mob;
    }

    /** Hits a new mob at full strength. Returns the damage. */
    private static float attack(EntityType<? extends LivingEntity> type, float health) {
        LivingEntity mob = spawn(type, health);
        float before = mob.getHealth();
        ((SelfTestAccess) player).toolheirlooms$setAttackStrengthTicker(1000);
        player.attack(mob);
        float damage = before - mob.getHealth();
        mob.discard();
        return damage;
    }

    /** What the weapon makes of 7 damage. */
    private static float damage(ItemStack weapon, EntityType<? extends LivingEntity> type) {
        return TestCompat.damage(level, player, weapon, TestCompat.create(type, level), 7);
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
        List<ItemEntity> found = droppedKeepsakes();
        List<ItemStack> stacks = found.stream().map(ItemEntity::getItem).toList();
        found.forEach(ItemEntity::discard);
        return stacks;
    }

    private static List<ItemEntity> droppedKeepsakes() {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(POS).inflate(8), e -> e.getItem().is(ModContent.keepsake()));
    }

    private static ItemStack heirloom(Item item, Memory... memories) {
        ItemStack stack = new ItemStack(item);
        ItemData.setLineage(stack, new Lineage(List.of(memories)));
        return stack;
    }

    private static ItemStack keepsake(ToolKind kind, Memory... memories) {
        ItemStack stack = heirloom(ModContent.keepsake(), memories);
        ItemData.setToolKind(stack, kind);
        return stack;
    }

    private static Lineage lineage(Memory memory, int count) {
        return Lineage.NONE.with(new Memory(memory.subject(), memory.id(), count));
    }

    private static void enchant(ItemStack stack) {
        TestCompat.enchant(level, stack);
    }

    private static Usage usage(ItemStack stack) {
        return ItemData.usage(stack);
    }

    private static int used(ItemStack stack, Memory subject) {
        return usage(stack).memories().stream().filter(subject::isAbout).mapToInt(Memory::count).sum();
    }

    private static String key(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).toString();
    }

    private static boolean near(float a, float b) {
        return Math.abs(a - b) < 0.001F;
    }
}
