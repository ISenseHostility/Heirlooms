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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import tech.jarno.toolheirlooms.compat.ItemData;
import tech.jarno.toolheirlooms.heirloom.ToolLife;
import tech.jarno.toolheirlooms.heirloom.Tooltips;

import java.util.function.Consumer;
import java.util.function.Predicate;

@Mixin(ItemStack.class)
abstract class ItemStackMixin {

    /** Before the tool loses durability, so the last block counts too. */
    @Inject(method = "mineBlock", at = @At("HEAD"))
    private void toolheirlooms$rememberBlock(Level level, BlockState state, BlockPos pos, Player owner, CallbackInfo info) {
        if (owner instanceof ServerPlayer player) {
            ToolLife.onBlockMined(player, (ItemStack) (Object) this, state, pos);
        }
    }

    /** When a player takes it out of a crafting table, or anything else that makes items. */
    @Inject(method = "onCraftedBy", at = @At("HEAD"))
    private void toolheirlooms$celebrate(Player owner, int amount, CallbackInfo info) {
        if (owner instanceof ServerPlayer player) {
            ToolLife.onCrafted(player, (ItemStack) (Object) this);
        }
    }

    /**
     * The game compares the number of components first, so the first use would still make the tool bob down and up, even though
     * SwapAnimation says to ignore what changed.
     */
    @Inject(method = "matchesIgnoringComponents(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;"
            + "Ljava/util/function/Predicate;)Z", at = @At("RETURN"), cancellable = true)
    private static void toolheirlooms$ignoreFirstUse(ItemStack a, ItemStack b, Predicate<DataComponentType<?>> ignored, CallbackInfoReturnable<Boolean> info) {
        if (!info.getReturnValueZ() && a.has(ItemData.USAGE) != b.has(ItemData.USAGE) && ignored.test(ItemData.USAGE)) {
            info.setReturnValue(ItemStack.matchesIgnoringComponents(ItemData.withoutUsage(a), ItemData.withoutUsage(b), ignored));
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
