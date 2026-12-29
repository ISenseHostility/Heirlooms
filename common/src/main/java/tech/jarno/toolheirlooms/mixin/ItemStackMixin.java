package tech.jarno.toolheirlooms.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.TooltipProvider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import tech.jarno.toolheirlooms.ModContent;
import tech.jarno.toolheirlooms.heirloom.ToolLife;

import java.util.function.Consumer;

@Mixin(ItemStack.class)
abstract class ItemStackMixin {

    @Shadow
    public abstract <T extends TooltipProvider> void addToTooltip(DataComponentType<T> type, Item.TooltipContext context, TooltipDisplay display,
                                                                  Consumer<Component> consumer, TooltipFlag flag);

    /** Before the tool loses durability, so the last block counts too. */
    @Inject(method = "mineBlock", at = @At("HEAD"))
    private void toolheirlooms$rememberBlock(Level level, BlockState state, BlockPos pos, Player owner, CallbackInfo info) {
        if (owner instanceof ServerPlayer player) {
            ToolLife.onBlockMined(player, (ItemStack) (Object) this, state, pos);
        }
    }

    @Inject(method = "addDetailsToTooltip", at = @At("HEAD"))
    private void toolheirlooms$addTooltip(Item.TooltipContext context, TooltipDisplay display, Player player, TooltipFlag flag,
                                          Consumer<Component> builder, CallbackInfo info) {
        addToTooltip(ModContent.LINEAGE, context, display, builder, flag);
        addToTooltip(ModContent.USAGE, context, display, builder, flag);
        addToTooltip(ModContent.TOOL_KIND, context, display, builder, flag);
    }
}
