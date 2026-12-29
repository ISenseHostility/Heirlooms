package tech.jarno.toolheirlooms.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import tech.jarno.toolheirlooms.compat.ItemData;
import tech.jarno.toolheirlooms.heirloom.ToolLife;
import tech.jarno.toolheirlooms.heirloom.Tooltips;

import java.util.function.Consumer;

@Mixin(ItemStack.class)
abstract class ItemStackMixin {

    /** Before the tool loses durability, so the last block counts too. */
    @Inject(method = "mineBlock", at = @At("HEAD"))
    private void toolheirlooms$rememberBlock(Level level, BlockState state, BlockPos pos, Player owner, CallbackInfo info) {
        if (owner instanceof ServerPlayer player) {
            ToolLife.onBlockMined(player, (ItemStack) (Object) this, state, pos);
        }
    }

    /** Right below the name. */
    @Inject(method = "addDetailsToTooltip", at = @At("HEAD"))
    private void toolheirlooms$addTooltip(Item.TooltipContext context, TooltipDisplay display, Player player, TooltipFlag flag,
                                          Consumer<Component> builder, CallbackInfo info) {
        ItemStack stack = (ItemStack) (Object) this;
        if (display.shows(ItemData.LINEAGE)) {
            Tooltips.addLineage(stack, builder);
        }
        if (display.shows(ItemData.USAGE)) {
            Tooltips.addUsage(stack, builder);
        }
        if (display.shows(ItemData.TOOL_KIND)) {
            Tooltips.addToolKind(stack, builder);
        }
    }
}
