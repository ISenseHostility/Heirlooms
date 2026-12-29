package tech.jarno.toolheirlooms.heirloom;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import tech.jarno.toolheirlooms.ModContent;

/** Follows a player's tools from their first use until they break. */
public final class ToolLife {

    private ToolLife() {
    }

    public static void onBlockMined(ServerPlayer player, ItemStack tool, BlockState state, BlockPos pos) {
        ToolKind kind = ToolKind.of(tool).orElse(null);
        if (kind == null || !kind.mines()) {
            return;
        }
        boolean harvested = kind == ToolKind.HOE && Bonuses.isRipeCrop(state);
        // Only blocks the tool is made for, and not the ones that break at a touch
        boolean mined = tool.getDestroySpeed(state) > 1 && state.getDestroySpeed(player.level(), pos) > 0;
        if (harvested || mined) {
            remember(tool, Memory.of(state.getBlock()));
        }
    }

    public static void onMobKilled(LivingEntity victim, DamageSource source) {
        // Only hits with the tool itself: an arrow's or trident's weapon isn't the one in the player's hand
        if (source.getDirectEntity() instanceof ServerPlayer player && !player.hasInfiniteMaterials()) {
            ItemStack weapon = source.getWeaponItem();
            if (weapon != null && ToolKind.of(weapon).isPresent()) {
                remember(weapon, Memory.of(victim.getType()));
            }
        }
    }

    private static void remember(ItemStack tool, Memory use) {
        tool.set(ModContent.USAGE, tool.getOrDefault(ModContent.USAGE, Usage.NONE).with(use));
    }

    /** @param broken a copy of the tool from right before it disappeared */
    public static void onToolBroken(ServerPlayer player, ItemStack broken) {
        ToolKind.of(broken).ifPresent(kind -> {
            ItemStack keepsake = keepsakeOf(broken, kind);
            if (!keepsake.isEmpty()) {
                // On the ground and not in the inventory: the game still clears the hand that held the tool after this
                player.spawnAtLocation(player.level(), keepsake);
            }
        });
    }

    /** Nothing if there's nothing to remember, such as for a hoe that only tilled. */
    static ItemStack keepsakeOf(ItemStack tool, ToolKind kind) {
        Lineage inherited = tool.getOrDefault(ModContent.LINEAGE, Lineage.NONE);
        Lineage lineage = tool.getOrDefault(ModContent.USAGE, Usage.NONE).favorite().map(inherited::with).orElse(inherited);
        if (lineage.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack keepsake = new ItemStack(ModContent.keepsake());
        keepsake.set(ModContent.LINEAGE, lineage);
        keepsake.set(ModContent.TOOL_KIND, kind);
        return keepsake;
    }
}
