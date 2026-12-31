package tech.jarno.toolheirlooms.compat;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import tech.jarno.toolheirlooms.Heirlooms;

import java.util.Optional;

/** What has another name in other versions of Minecraft. */
public final class Compat {

    private Compat() {
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Heirlooms.MOD_ID, path);
    }

    /** Empty if it doesn't exist (anymore). */
    public static Optional<Block> block(String id) {
        return Optional.ofNullable(Identifier.tryParse(id)).flatMap(BuiltInRegistries.BLOCK::getOptional);
    }

    /** Empty if it doesn't exist (anymore). */
    public static Optional<EntityType<?>> mob(String id) {
        return Optional.ofNullable(Identifier.tryParse(id)).flatMap(BuiltInRegistries.ENTITY_TYPE::getOptional);
    }

    /** What a block or mob that an older world remembers is called now. Chains are the only ones with a new name since 1.20.1. */
    public static String currentId(String id) {
        return id.equals("minecraft:chain") ? "minecraft:iron_chain" : id;
    }

    public static TagKey<Item> itemTag(String id) {
        return TagKey.create(Registries.ITEM, Identifier.parse(id));
    }

    public static Item.Properties itemProperties(String name) {
        return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id(name)));
    }

    /** Stays there until someone picks it up. */
    public static void drop(ServerPlayer player, ItemStack stack) {
        ItemEntity item = player.spawnAtLocation(player.level(), stack);
        if (item != null) {
            item.setUnlimitedLifetime();
        }
    }
}
