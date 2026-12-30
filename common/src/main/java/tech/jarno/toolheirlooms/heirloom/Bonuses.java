package tech.jarno.toolheirlooms.heirloom;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import tech.jarno.toolheirlooms.compat.Foods;
import tech.jarno.toolheirlooms.compat.ItemData;

import java.util.ArrayList;
import java.util.List;

/** What an heirloom is better at. The amounts are for one memory, and memories of the same thing add up. */
public final class Bonuses {

    public static final float MINING_SPEED = 0.05F;
    public static final float DAMAGE = 0.5F;
    public static final float CROP_CHANCE = 0.1F;

    private Bonuses() {
    }

    /** How much faster the tool mines the block, 1 if it doesn't. */
    public static float miningSpeed(ItemStack tool, BlockState state) {
        Lineage lineage = ItemData.lineage(tool);
        return lineage.isEmpty() ? 1 : 1 + MINING_SPEED * lineage.count(Memory.of(state.getBlock()));
    }

    public static float damage(ItemStack weapon, Entity victim) {
        Lineage lineage = ItemData.lineage(weapon);
        return lineage.isEmpty() ? 0 : DAMAGE * lineage.count(Memory.of(victim.getType()));
    }

    /** Sometimes adds one more of what the crop is grown for. */
    public static List<ItemStack> harvest(ItemStack tool, BlockState state, ServerLevel level, List<ItemStack> drops) {
        Lineage lineage = ItemData.lineage(tool);
        if (lineage.isEmpty() || drops.isEmpty() || !isRipeCrop(state)) {
            return drops;
        }
        int memories = lineage.count(Memory.of(state.getBlock()));
        if (memories == 0 || level.getRandom().nextFloat() >= CROP_CHANCE * memories) {
            return drops;
        }
        // Wheat instead of its seeds. Carrots and potatoes are their own seeds, and there can be a poisonous potato next to those.
        Item seeds = state.getBlock().asItem();
        boolean eaten = Foods.isFood(seeds);
        ItemStack produce = drops.stream().filter(drop -> drop.is(seeds) == eaten).findFirst().orElse(drops.get(0));
        List<ItemStack> result = new ArrayList<>(drops);
        result.add(produce.copyWithCount(1));
        return result;
    }

    public static boolean isCrop(Block block) {
        return block instanceof CropBlock || block instanceof NetherWartBlock;
    }

    public static boolean isRipeCrop(BlockState state) {
        return state.getBlock() instanceof CropBlock crop ? crop.isMaxAge(state)
                : state.getBlock() instanceof NetherWartBlock && state.getValue(NetherWartBlock.AGE) == NetherWartBlock.MAX_AGE;
    }
}
