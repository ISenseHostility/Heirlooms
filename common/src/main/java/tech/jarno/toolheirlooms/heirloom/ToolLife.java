package tech.jarno.toolheirlooms.heirloom;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import tech.jarno.toolheirlooms.ModContent;
import tech.jarno.toolheirlooms.compat.Advancements;
import tech.jarno.toolheirlooms.compat.Compat;
import tech.jarno.toolheirlooms.compat.ItemData;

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

    /** @param weapon what the attacker hit with, null if they didn't use an item */
    public static void onMobKilled(LivingEntity victim, DamageSource source, ItemStack weapon) {
        // Only hits with the tool itself: an arrow's or trident's weapon isn't the one in the player's hand, and Thorns
        // hurts a mob while the player only holds the tool
        if (weapon != null && source.getDirectEntity() instanceof ServerPlayer player && !player.getAbilities().instabuild
                && !source.is(DamageTypes.THORNS) && ToolKind.of(weapon).isPresent()) {
            remember(weapon, Memory.of(victim.getType()));
        }
    }

    private static void remember(ItemStack tool, Memory use) {
        ItemData.setUsage(tool, ItemData.usage(tool).with(use));
    }

    /** @param broken a copy of the tool from right before it disappeared */
    public static void onToolBroken(ServerPlayer player, ItemStack broken) {
        ToolKind.of(broken).ifPresent(kind -> {
            ItemStack keepsake = keepsakeOf(broken, kind);
            if (!keepsake.isEmpty()) {
                // On the ground and not in the inventory: the game still clears the hand that held the tool after this
                Compat.drop(player, keepsake);
            }
        });
    }

    public static void onCrafted(ServerPlayer player, ItemStack stack) {
        Lineage lineage = ItemData.lineage(stack);
        if (lineage.isEmpty() || ItemData.toolKind(stack) != null) {
            return;
        }
        Advancements.award(player, "heirloom");
        if (lineage.generation() == Lineage.MAX_GENERATIONS) {
            Advancements.award(player, "fifth_generation");
            if (lineage.count(lineage.memories().get(0)) == lineage.memories().size()) {
                Advancements.award(player, "same_memories");
            }
        }
    }

    /**
     * Whether it can become a keepsake before it breaks: after as many uses as it has durability. A new tool breaks before that,
     * so this is for the ones that were repaired, or that hardly wear out, like a hoe that only harvests.
     */
    static boolean canRetire(ItemStack tool) {
        return tool.getMaxDamage() > 0 && ItemData.usage(tool).total() >= tool.getMaxDamage() && ToolKind.of(tool).isPresent();
    }

    /** Nothing if there's nothing to remember, such as for a hoe that only tilled. */
    static ItemStack keepsakeOf(ItemStack tool, ToolKind kind) {
        Lineage inherited = ItemData.lineage(tool);
        Lineage lineage = ItemData.usage(tool).favorite()
                .map(memory -> ItemData.customName(tool).map(memory::ofTool).orElse(memory))
                .map(inherited::with).orElse(inherited);
        if (lineage.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack keepsake = new ItemStack(ModContent.keepsake());
        ItemData.setLineage(keepsake, lineage);
        ItemData.setToolKind(keepsake, kind);
        return keepsake;
    }
}
