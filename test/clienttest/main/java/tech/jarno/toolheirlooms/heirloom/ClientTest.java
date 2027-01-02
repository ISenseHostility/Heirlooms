package tech.jarno.toolheirlooms.heirloom;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import tech.jarno.toolheirlooms.ModContent;
import tech.jarno.toolheirlooms.compat.ClientTestCompat;
import tech.jarno.toolheirlooms.compat.ClientTestGui;
import tech.jarno.toolheirlooms.compat.ClientTestHands;
import tech.jarno.toolheirlooms.compat.Compat;
import tech.jarno.toolheirlooms.compat.ItemData;
import tech.jarno.toolheirlooms.mixin.ClientTestMining;
import tech.jarno.toolheirlooms.mixin.ClientTestMouse;
import tech.jarno.toolheirlooms.mixin.ClientTestScreen;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Plays the real game with the real keys: mines, fights, farms, crafts and looks at tooltips. clienttest.py adds this class
 * to a copy of the mod, so it's never part of the released jars.
 *
 * <p>The test is a thread of its own that waits for the game, so that a slow computer can't make it fail.
 */
public final class ClientTest {

    /** What this player does: "single" plays alone, "miner" and "crafter" play together on a server. */
    private static final String ROLE = System.getenv().getOrDefault("CLIENTTEST_ROLE", "single");
    private static final String LANGUAGE = System.getenv().getOrDefault("CLIENTTEST_LANGUAGE", "nl_nl");
    /** What the pickaxe is called that breaks. */
    private static final String NAME = "Old Faithful";
    private static final long TIMEOUT = 180_000;
    /** The block the player looks at, right in front of their eyes. */
    private static final BlockPos TARGET = new BlockPos(0, 101, 2);
    private static final List<String> RESULTS = new ArrayList<>();

    private static Minecraft game;
    private static boolean started;
    private static int passed, failed;
    private static volatile Runnable everyTick = () -> {};
    /** The mouse in an open screen, in GUI pixels. Null when it's in the game. */
    private static volatile Slot hovered;

    public static void tick(Minecraft minecraft) {
        game = minecraft;
        if (game.player == null || game.level == null) {
            return;
        }
        if (!started) {
            started = true;
            Thread thread = new Thread(ClientTest::run, "Client test");
            thread.setDaemon(true);
            thread.start();
        }
        ClientTestMouse mouse = (ClientTestMouse) game.mouseHandler;
        mouse.toolheirlooms$setGrabbed(ClientTestGui.screen(game) == null);
        if (hovered != null && ClientTestGui.screen(game) instanceof ClientTestScreen screen) {
            double scale = game.getWindow().getGuiScale();
            mouse.toolheirlooms$setX((screen.toolheirlooms$left() + hovered.x + 8) * scale);
            mouse.toolheirlooms$setY((screen.toolheirlooms$top() + hovered.y + 8) * scale);
        }
        everyTick.run();
    }

    private static void run() {
        try {
            await("the world is there", () -> ClientTestGui.screen(game) == null && game.player.isAlive());
            switch (ROLE) {
                case "miner" -> {
                    mineUntilItBreaks(false);
                    leaveKeepsake();
                }
                case "crafter" -> {
                    walkOverKeepsake();
                    pickUpAndCraft(ToolKind.PICKAXE, Items.DIAMOND_PICKAXE);
                    tooltipsOfTheHeirloom();
                }
                default -> single();
            }
        } catch (Throwable t) {
            check("no exceptions", false, t);
            t.printStackTrace(System.out);
        }
        report("DONE passed=" + passed + " failed=" + failed);
        try {
            Files.write(Path.of("clienttest.log"), RESULTS);
        } catch (IOException e) {
            e.printStackTrace(System.out);
        }
        // The other player may still need this one's world, so a player on a server waits until clienttest.py stops the game
        if (ROLE.equals("single")) {
            client(game::stop);
        }
    }

    // -------------------------------------------------------------------------------------------------------------- Tests

    private static void single() {
        reload();
        command("fill -8 99 -8 8 99 16 minecraft:stone_bricks");
        command("fill -8 100 -8 8 106 16 minecraft:air");
        command("gamemode survival @a");
        command("time set noon");
        command("tp @a 0.5 100 0.5");
        await("standing on the floor", () -> game.player.onGround() && game.player.getY() == 100);

        ItemStack pickaxe = worn(new ItemStack(Items.IRON_PICKAXE), 3);
        ClientTestCompat.rename(pickaxe, NAME);
        give(0, pickaxe);
        mineUntilItBreaks(true);
        give(1, new ItemStack(Items.DIAMOND_PICKAXE));
        setBlock("crafting_table");
        pickUpAndCraft(ToolKind.PICKAXE, Items.DIAMOND_PICKAXE);
        // The player's own game shows the heirloom before the server has made it, and that needs the crafting table
        MinecraftServer server = game.getSingleplayerServer();
        await("the server made the heirloom", () -> {
            for (int i = 0; i < 36; i++) {
                ItemStack stack = player(server).getInventory().getItem(i);
                if (stack.is(Items.DIAMOND_PICKAXE) && !ItemData.lineage(stack).isEmpty()) return true;
            }
            return false;
        });
        setBlock("air");
        advancements();
        clearInventory();

        keepMining();
        kill("sword", new ItemStack(Items.IRON_SWORD), "skeleton", 2.5, false);
        if (ClientTestCompat.spear() != null) {
            kill("spear", new ItemStack(ClientTestCompat.spear()), "zombie", 4, false);
            kill("charging spear", new ItemStack(ClientTestCompat.spear()), "zombie", 12, true);
        }
        harvest();
        retire();
        tooltips();
    }

    private static void mineUntilItBreaks(boolean alone) {
        lookAt(TARGET);
        Predicate<ItemStack> pickaxe = stack -> stack.is(Items.IRON_PICKAXE);
        await("holding the pickaxe", () -> pickaxe.test(game.player.getMainHandItem()));
        if (alone) {
            // A new block every time, until the pickaxe is gone
            for (int i = 0; i < 3; i++) {
                setBlock("deepslate");
                hold(game.options.keyAttack, true);
                await("mined block " + (i + 1), () -> game.level.getBlockState(TARGET).isAir());
                hold(game.options.keyAttack, false);
            }
        } else {
            hold(game.options.keyAttack, true);
        }
        await("the pickaxe broke", () -> game.player.getMainHandItem().isEmpty() || !pickaxe.test(game.player.getMainHandItem()));
        hold(game.options.keyAttack, false);
        check("the pickaxe broke", true, "");
    }

    /** The Keepsake falls at the feet of who broke the tool. Throws it on the ground again for the other player. */
    private static void leaveKeepsake() {
        await("picked up the keepsake", () -> find(stack -> stack.is(ModContent.keepsake())) >= 0);
        press(game.options.keyHotbarSlots[client(() -> find(stack -> stack.is(ModContent.keepsake())))]);
        await("holding the keepsake", () -> game.player.getMainHandItem().is(ModContent.keepsake()));
        lookAt(new Vec3(0.5, 90, 0.7));
        pause(5);
        press(game.options.keyDrop);
        hold(game.options.keyDown, true);
        await("walked away", () -> game.player.getZ() < -3);
        hold(game.options.keyDown, false);
        check("left the keepsake", client(() -> find(stack -> stack.is(ModContent.keepsake()))) < 0, "");
    }

    /** From behind it to the crafting table. */
    private static void walkOverKeepsake() {
        await("behind the keepsake", () -> game.level.getBlockState(TARGET).is(Blocks.CRAFTING_TABLE)
                && game.player.onGround() && game.player.getZ() < 0);
        hold(game.options.keyUp, true);
        await("in front of the crafting table", () -> game.player.getZ() > 1);
        hold(game.options.keyUp, false);
    }

    private static void pickUpAndCraft(ToolKind kind, Item tool) {
        await("picked up the keepsake", () -> find(stack -> stack.is(ModContent.keepsake())) >= 0);
        ItemStack keepsake = client(() -> game.player.getInventory().getItem(find(stack -> stack.is(ModContent.keepsake()))).copy());
        Lineage lineage = ItemData.lineage(keepsake);
        check("the keepsake remembers the name of the pickaxe", lineage.memories().get(0).toolName().equals(Optional.of(NAME)), lineage);
        check("the keepsake remembers what was mined", ItemData.toolKind(keepsake) == kind && lineage.memories().size() == 1
                && lineage.memories().get(0).isAbout(Memory.of(Blocks.DEEPSLATE)), lineage);
        if (!ROLE.equals("single")) {
            showInventory();
            hover(stack -> stack.is(ModContent.keepsake()));
            screenshot("keepsake");
            client(() -> game.player.closeContainer());
        }

        await("the new tool is there", () -> find(stack -> stack.is(tool)) >= 0);
        lookAt(TARGET);
        await("the crafting table is there", () -> game.level.getBlockState(TARGET).is(Blocks.CRAFTING_TABLE));
        await("looking at it", ClientTest::looksAtTarget);
        press(game.options.keyUse);
        await("the crafting table opened", () -> ClientTestGui.screen(game) instanceof CraftingScreen);
        moveToGrid(stack -> stack.is(ModContent.keepsake()), 1);
        moveToGrid(stack -> stack.is(tool), 5);
        await("there is a result", () -> !game.player.containerMenu.getSlot(0).getItem().isEmpty());
        client(() -> hovered = game.player.containerMenu.getSlot(0));
        screenshot("crafting");
        client(() -> ClientTestCompat.click(game, 0, true));
        await("the grid is empty", () -> game.player.containerMenu.getSlot(1).getItem().isEmpty() && game.player.containerMenu.getSlot(5).getItem().isEmpty());
        client(() -> {
            hovered = null;
            game.player.closeContainer();
        });
        await("the heirloom is there", () -> find(stack -> stack.is(tool)) >= 0);
        ItemStack heirloom = client(() -> game.player.getInventory().getItem(find(stack -> stack.is(tool))).copy());
        check("crafted an heirloom", ItemData.lineage(heirloom).equals(lineage) && find(stack -> stack.is(ModContent.keepsake())) < 0, ItemData.lineage(heirloom));
    }

    private static void advancements() {
        MinecraftServer server = game.getSingleplayerServer();
        await("the advancements for the keepsake and the heirloom", () -> ClientTestCompat.hasAdvancement(player(server), "keepsake")
                && ClientTestCompat.hasAdvancement(player(server), "heirloom"));
        check("no other advancements", !ClientTestCompat.hasAdvancement(player(server), "fifth_generation"), "");
        screenshot("advancement");
        command("advancement grant @a from toolheirlooms:keepsake");
        client(() -> ClientTestCompat.openAdvancements(game));
        // The server first answers which tab the game opened. This screen pauses the game, so the player has no ticks to count.
        int[] ticks = {0};
        client(() -> everyTick = () -> ticks[0]++);
        await("the tab is open", () -> ticks[0] >= 20);
        client(() -> everyTick = () -> {});
        client(() -> ClientTestCompat.showOwnTab(game));
        screenshot("advancements");
        client(() -> ClientTestGui.open(game, null));
    }

    private static void tooltipsOfTheHeirloom() {
        showInventory();
        tooltip("heirloom", stack -> !ItemData.lineage(stack).isEmpty(), "2nd Generation", NAME + " remembers 1 × Deepslate", "+5% Mining Speed");
        client(() -> game.player.closeContainer());
    }

    /** The count changes while a block is half mined, like it does with a slow connection. */
    private static void keepMining() {
        ItemStack pickaxe = new ItemStack(Items.WOODEN_PICKAXE);
        ClientTestCompat.unbreakable(pickaxe);
        give(0, pickaxe);
        setBlock("deepslate");
        lookAt(TARGET);
        await("holding the wooden pickaxe", () -> game.player.getMainHandItem().is(Items.WOODEN_PICKAXE));
        // The game only notices the new tool in its next tick, and then the hand goes down once
        pause(5);
        await("the hand is up", () -> game.player.getAttackStrengthScale(0) == 1 && hand() == 1);
        await("looking at the block", ClientTest::looksAtTarget);
        int[] seen = {0, 0, 0};
        float[] last = {0};
        everyTick = () -> {
            boolean there = game.level.getBlockState(TARGET).is(Blocks.DEEPSLATE);
            if (hand() < 1) seen[1]++;
            if (there && progress() < last[0]) seen[2]++;
            last[0] = there ? progress() : 0;
            // Another use while the game is in the middle of the block
            if (there && progress() > 0.1F * (seen[0] + 1) && seen[0] < 5) {
                seen[0]++;
                MinecraftServer server = game.getSingleplayerServer();
                server.execute(() -> {
                    ItemStack held = player(server).getMainHandItem();
                    ItemData.setUsage(held, ItemData.usage(held).with(Memory.of(Blocks.STONE)));
                });
            }
        };
        hold(game.options.keyAttack, true);
        await("mined the block", () -> game.level.getBlockState(TARGET).isAir());
        await("the count arrived", () -> ItemData.usage(game.player.getMainHandItem()).memories().stream().mapToInt(Memory::count).sum() == 6);
        client(() -> everyTick = () -> {});
        hold(game.options.keyAttack, false);
        check("mines on while the count changes", seen[0] == 5 && seen[2] == 0, seen[0] + " changes, started over " + seen[2] + " times");
        check("the tool doesn't bob", seen[1] == 0, seen[1] + " ticks");
        screenshot("mining");
    }

    private static void kill(String name, ItemStack weapon, String mob, double distance, boolean charge) {
        give(0, weapon);
        command("tp @a 0.5 100 0.5");
        command("effect give @a minecraft:resistance 1000 4 true");
        command("summon minecraft:" + mob + " 0.5 100 " + (0.5 + distance) + " {NoAI:1b,Health:1f,PersistenceRequired:1b,equipment:{head:{id:\"minecraft:stone\",count:1}},"
                + "ArmorItems:[{},{},{},{id:\"minecraft:stone\",Count:1b}]}");
        EntityType<?> type = Compat.mob("minecraft:" + mob).orElseThrow();
        await("the " + mob + " is there", () -> mobs(type) == 1);
        await("holding the " + name, () -> game.player.getMainHandItem().is(weapon.getItem()) && game.player.getAttackStrengthScale(0) == 1);
        lookAt(new Vec3(0.5, 101, 0.5 + distance));
        if (charge) {
            hold(game.options.keyUse, true);
            await("charging", () -> game.player.isUsingItem());
            hold(game.options.keyUp, true);
            hold(game.options.keySprint, true);
        } else {
            pause(5);
            press(game.options.keyAttack);
        }
        await("killed the " + mob + " with the " + name, () -> used(game.player.getMainHandItem(), Memory.of(type)) == 1);
        hold(game.options.keyUse, false);
        hold(game.options.keyUp, false);
        hold(game.options.keySprint, false);
        check("the " + name + " counts the kill", true, ItemData.usage(client(() -> game.player.getMainHandItem())));
        await("the " + mob + " is gone", () -> mobs(type) == 0);
        command("tp @a 0.5 100 0.5");
        clearInventory();
        await("back at the start", () -> game.player.getZ() == 0.5);
    }

    private static void harvest() {
        ItemStack hoe = new ItemStack(Items.IRON_HOE);
        ItemData.setLineage(hoe, new Lineage(List.of(Memory.of(Blocks.POTATOES))));
        give(0, hoe);
        command("setblock 0 99 2 minecraft:farmland");
        command("setblock 0 100 2 minecraft:potatoes[age=7]");
        BlockPos crop = new BlockPos(0, 100, 2);
        await("the crop is there", () -> game.level.getBlockState(crop).is(Blocks.POTATOES) && game.player.getMainHandItem().is(Items.IRON_HOE));
        lookAt(new Vec3(0.5, 100.2, 2.5));
        pause(5);
        press(game.options.keyAttack);
        await("harvested", () -> game.level.getBlockState(crop).isAir());
        await("counted", () -> used(game.player.getMainHandItem(), Memory.of(Blocks.POTATOES)) == 1);
        check("the hoe counts the harvest", true, "");
        command("setblock 0 99 2 minecraft:stone_bricks");
        clearInventory();
    }

    /** In the small grid of the inventory, like a player does. */
    private static void retire() {
        ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
        ClientTestCompat.rename(pickaxe, NAME);
        ItemData.setUsage(pickaxe, new Usage(List.of(new Memory(Memory.Subject.BLOCK, "minecraft:deepslate", pickaxe.getMaxDamage()))));
        give(0, pickaxe);
        await("the old pickaxe is there", () -> find(stack -> stack.is(Items.IRON_PICKAXE)) >= 0);
        showInventory();
        tooltip("retire", stack -> stack.is(Items.IRON_PICKAXE), "Mostly used on Deepslate (250)", "Craft on its own to get its Keepsake");
        moveToGrid(stack -> stack.is(Items.IRON_PICKAXE), 1);
        await("there is a keepsake", () -> game.player.containerMenu.getSlot(0).getItem().is(ModContent.keepsake()));
        client(() -> hovered = game.player.containerMenu.getSlot(0));
        screenshot("retiring");
        client(() -> ClientTestCompat.click(game, 0, true));
        MinecraftServer server = game.getSingleplayerServer();
        await("the server made the keepsake", () -> player(server).getInventory().countItem(ModContent.keepsake()) == 1);
        await("took the keepsake", () -> find(stack -> stack.is(ModContent.keepsake())) >= 0);
        client(() -> {
            hovered = null;
            game.player.closeContainer();
        });
        ItemStack keepsake = client(() -> game.player.getInventory().getItem(find(stack -> stack.is(ModContent.keepsake()))).copy());
        check("retired the pickaxe", ItemData.toolKind(keepsake) == ToolKind.PICKAXE && ItemData.lineage(keepsake).memories().equals(
                List.of(new Memory(Memory.Subject.BLOCK, "minecraft:deepslate", 250).ofTool(NAME))), ItemData.lineage(keepsake));
        pause(10);
        check("the old pickaxe is gone", client(() -> find(stack -> stack.is(Items.IRON_PICKAXE))) < 0 && player(server).getInventory().countItem(Items.IRON_PICKAXE) == 0, "");
        clearInventory();
    }

    private static void tooltips() {
        ItemStack used = new ItemStack(Items.IRON_PICKAXE);
        ItemData.setUsage(used, new Usage(List.of(new Memory(Memory.Subject.BLOCK, "minecraft:stone", 1234))));
        ItemStack keepsake = with(ModContent.keepsake(), new Memory(Memory.Subject.BLOCK, "minecraft:deepslate", 812));
        ItemData.setToolKind(keepsake, ToolKind.PICKAXE);
        give(9, used);
        give(11, keepsake);
        give(13, with(Items.DIAMOND_PICKAXE, new Memory(Memory.Subject.BLOCK, "minecraft:deepslate", 2031)));
        give(15, with(Items.DIAMOND_SWORD, new Memory(Memory.Subject.MOB, "minecraft:zombie", 44)));
        give(20, with(Items.NETHERITE_PICKAXE, new Memory(Memory.Subject.BLOCK, "minecraft:stone", 1988).ofTool(NAME)));
        give(17, with(Items.DIAMOND_HOE, new Memory(Memory.Subject.BLOCK, "minecraft:potatoes", 91)));
        await("the tools are there", () -> find(stack -> stack.is(Items.DIAMOND_HOE)) >= 0);
        showInventory();
        tooltip("used", stack -> stack.is(Items.IRON_PICKAXE), "Mostly used on Stone (1,234)", "Craft on its own to get its Keepsake");
        tooltip("keepsake", stack -> stack.is(ModContent.keepsake()), "Keepsake", "Remembers 812 × Deepslate", "+5% Mining Speed", "Craft with a new pickaxe");
        tooltip("block", stack -> stack.is(Items.DIAMOND_PICKAXE), "2nd Generation", "Remembers 2,031 × Deepslate", "+5% Mining Speed");
        tooltip("mob", stack -> stack.is(Items.DIAMOND_SWORD), "2nd Generation", "Remembers 44 × Zombie", "+0.5 Damage");
        tooltip("crop", stack -> stack.is(Items.DIAMOND_HOE), "2nd Generation", "Remembers 91 × Potatoes", "+10% Extra Crop Chance");
        tooltip("named", stack -> stack.is(Items.NETHERITE_PICKAXE), "2nd Generation", NAME + " remembers 1,988 × Stone", "+5% Mining Speed");
        translation();
        client(() -> game.player.closeContainer());
    }

    /** The same tooltips in another language, which clienttest.py picks. */
    private static void translation() {
        CompletableFuture<Void> loaded = client(() -> {
            game.options.languageCode = LANGUAGE;
            game.getLanguageManager().setSelected(LANGUAGE);
            return game.reloadResourcePacks();
        });
        loaded.join();
        // The loading screen takes a moment to fade away
        pause(60);
        JsonObject texts;
        try (Reader reader = new InputStreamReader(ClientTest.class.getResourceAsStream("/assets/toolheirlooms/lang/" + LANGUAGE + ".json"), StandardCharsets.UTF_8)) {
            texts = JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        Function<String, String> text = key -> texts.get(key).getAsString();
        String deepslate = Blocks.DEEPSLATE.getName().getString(), stone = Blocks.STONE.getName().getString();
        tooltip("translated-keepsake", stack -> stack.is(ModContent.keepsake()), text.apply("item.toolheirlooms.keepsake"),
                String.format(text.apply("toolheirlooms.remembers"), "812", deepslate), String.format(text.apply("toolheirlooms.bonus.speed"), 5),
                String.format(text.apply("toolheirlooms.pass_on"), text.apply("toolheirlooms.tool.pickaxe")));
        tooltip("translated-named", stack -> stack.is(Items.NETHERITE_PICKAXE), text.apply("toolheirlooms.generation.2"),
                String.format(text.apply("toolheirlooms.remembers.named"), "1,988", stone, NAME));
        tooltip("translated-used", stack -> stack.is(Items.IRON_PICKAXE), String.format(text.apply("toolheirlooms.mostly_used"), stone, "1,234"),
                text.apply("toolheirlooms.retire"));
    }

    /** Checks the texts, and makes a screenshot to look at. */
    private static void tooltip(String name, Predicate<ItemStack> which, String... texts) {
        ItemStack stack = client(() -> game.player.getInventory().getItem(find(which)));
        String lines = client(() -> Screen.getTooltipFromItem(game, stack).stream().map(Component::getString).collect(Collectors.joining(" | ")));
        check("tooltip " + name, List.of(texts).stream().allMatch(lines::contains), lines);
        hover(which);
        screenshot("tooltip-" + name);
    }

    // ------------------------------------------------------------------------------------------------------------ Helpers

    private static void check(String what, boolean ok, Object found) {
        if (ok) passed++; else failed++;
        report((ok ? "ok   " : "FAIL ") + what + "  (" + found + ")");
    }

    private static void report(String line) {
        RESULTS.add(line);
        System.out.println("[CLIENTTEST] " + line);
    }

    private static <T> T client(Supplier<T> action) {
        CompletableFuture<T> result = new CompletableFuture<>();
        game.execute(() -> complete(result, action));
        return result.join();
    }

    private static void client(Runnable action) {
        client(() -> {
            action.run();
            return true;
        });
    }

    private static void server(Consumer<MinecraftServer> action) {
        MinecraftServer server = game.getSingleplayerServer();
        CompletableFuture<Boolean> result = new CompletableFuture<>();
        server.execute(() -> complete(result, () -> {
            action.accept(server);
            return true;
        }));
        result.join();
    }

    private static <T> void complete(CompletableFuture<T> result, Supplier<T> action) {
        try {
            result.complete(action.get());
        } catch (Throwable t) {
            result.completeExceptionally(t);
        }
    }

    private static void await(String what, BooleanSupplier condition) {
        long end = System.currentTimeMillis() + TIMEOUT;
        while (!client(condition::getAsBoolean)) {
            if (System.currentTimeMillis() > end) {
                screenshot("stuck");
                throw new IllegalStateException("never happened: " + what);
            }
            sleep(20);
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Lets the game run for a number of its own ticks. */
    private static void pause(int ticks) {
        int until = client(() -> game.player.tickCount) + ticks;
        await(ticks + " ticks", () -> game.player.tickCount >= until);
    }

    private static ServerPlayer player(MinecraftServer server) {
        return server.getPlayerList().getPlayers().get(0);
    }

    private static void command(String command) {
        server(server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command));
    }

    /** Quick Play opens a world so early that Forge skips some of its data packs. */
    private static void reload() {
        CompletableFuture<CompletableFuture<Void>> reloading = new CompletableFuture<>();
        server(server -> reloading.complete(server.reloadResources(server.getPackRepository().getSelectedIds())));
        reloading.join().join();
    }

    private static void setBlock(String id) {
        if (!id.equals("air")) {
            // The player's own game breaks a block a bit earlier than the server
            MinecraftServer server = game.getSingleplayerServer();
            await("room for " + id, () -> server.overworld().getBlockState(TARGET).isAir());
        }
        command("setblock 0 101 2 minecraft:" + id);
        await(id + " is there", () -> game.level.getBlockState(TARGET).is(Compat.block("minecraft:" + id).orElseThrow()));
    }

    private static void give(int slot, ItemStack stack) {
        server(server -> player(server).getInventory().setItem(slot, stack));
    }

    private static void clearInventory() {
        // Also what still lies around, or the player picks it up right after this
        command("kill @e[type=item]");
        MinecraftServer server = game.getSingleplayerServer();
        await("empty hands", () -> {
            server.execute(() -> player(server).getInventory().clearContent());
            return game.player.getInventory().isEmpty();
        });
    }

    private static ItemStack worn(ItemStack stack, int usesLeft) {
        stack.setDamageValue(stack.getMaxDamage() - usesLeft);
        return stack;
    }

    private static ItemStack with(Item item, Memory memory) {
        ItemStack stack = new ItemStack(item);
        ItemData.setLineage(stack, new Lineage(List.of(memory)));
        return stack;
    }

    private static int used(ItemStack stack, Memory subject) {
        return ItemData.usage(stack).memories().stream().filter(subject::isAbout).mapToInt(Memory::count).sum();
    }

    /** The first slot of the player's inventory with it, or -1. */
    private static int find(Predicate<ItemStack> which) {
        for (int i = 0; i < 36; i++) {
            if (which.test(game.player.getInventory().getItem(i))) {
                return i;
            }
        }
        return -1;
    }

    private static int mobs(EntityType<?> type) {
        int count = 0;
        for (var entity : game.level.entitiesForRendering()) {
            if (entity.getType() == type) count++;
        }
        return count;
    }

    private static float progress() {
        return ((ClientTestMining) (MultiPlayerGameMode) game.gameMode).toolheirlooms$progress();
    }

    private static float hand() {
        return ClientTestHands.height(game);
    }

    private static void lookAt(BlockPos block) {
        await("standing in front of it", () -> game.player.onGround() && game.player.position().distanceTo(Vec3.atBottomCenterOf(block)) < 3);
        lookAt(Vec3.atCenterOf(block));
    }

    private static void lookAt(Vec3 point) {
        client(() -> game.player.lookAt(EntityAnchorArgument.Anchor.EYES, point));
    }

    private static boolean looksAtTarget() {
        return game.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit && hit.getBlockPos().equals(TARGET);
    }

    private static void hold(KeyMapping key, boolean down) {
        client(() -> KeyMapping.set(key.getDefaultKey(), down));
    }

    private static void press(KeyMapping key) {
        client(() -> KeyMapping.click(key.getDefaultKey()));
    }

    private static void showInventory() {
        client(() -> ClientTestGui.open(game, new InventoryScreen(game.player)));
        await("the inventory opened", () -> ClientTestGui.screen(game) instanceof InventoryScreen);
    }

    private static void hover(Predicate<ItemStack> which) {
        client(() -> hovered = slot(which));
        pause(3);
    }

    private static Slot slot(Predicate<ItemStack> which) {
        return game.player.containerMenu.slots.stream().filter(slot -> which.test(slot.getItem())).findFirst().orElseThrow();
    }

    private static void moveToGrid(Predicate<ItemStack> which, int target) {
        client(() -> ClientTestCompat.click(game, slot(which).index, false));
        client(() -> ClientTestCompat.click(game, target, false));
        await("it's in the grid", () -> which.test(game.player.containerMenu.getSlot(target).getItem()));
    }

    /** The game picks the file's name, so the report says which one it is. */
    private static void screenshot(String name) {
        // The game draws a few frames first, with what just changed
        int[] ticks = {0};
        Runnable before = everyTick;
        CompletableFuture<String> file = new CompletableFuture<>();
        client(() -> everyTick = () -> {
            before.run();
            if (++ticks[0] == 5) {
                Screenshot.grab(game.gameDirectory, ClientTestGui.picture(game), message -> file.complete(message.getString()));
            }
        });
        report("SCREENSHOT " + name + " " + file.join());
        client(() -> {
            everyTick = before;
            if (!(ClientTestGui.screen(game) instanceof InventoryScreen)) hovered = null;
        });
    }
}
