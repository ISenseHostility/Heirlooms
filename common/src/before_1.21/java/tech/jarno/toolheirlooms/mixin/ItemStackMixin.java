package tech.jarno.toolheirlooms.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import tech.jarno.toolheirlooms.heirloom.ToolLife;
import tech.jarno.toolheirlooms.heirloom.Tooltips;

import java.util.ArrayList;
import java.util.List;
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

    /** When a player takes it out of a crafting table, or anything else that makes items. */
    @Inject(method = "onCraftedBy", at = @At("HEAD"))
    private void toolheirlooms$celebrate(Level level, Player owner, int amount, CallbackInfo info) {
        if (owner instanceof ServerPlayer player) {
            ToolLife.onCrafted(player, (ItemStack) (Object) this);
        }
    }

    /** Where the game plays the breaking sound, right before the tool disappears. */
    @Inject(method = "hurtAndBreak", at = @At(value = "INVOKE", target = "Ljava/util/function/Consumer;accept(Ljava/lang/Object;)V", remap = false))
    private void toolheirlooms$leaveKeepsake(int damage, LivingEntity owner, Consumer<?> onBroken, CallbackInfo info) {
        if (owner instanceof ServerPlayer player) {
            ToolLife.onToolBroken(player, ((ItemStack) (Object) this).copy());
        }
    }

    /** Right below the name. */
    @Inject(method = "getTooltipLines", at = @At("RETURN"))
    private void toolheirlooms$addTooltip(Player player, TooltipFlag flag, CallbackInfoReturnable<List<Component>> info) {
        ItemStack stack = (ItemStack) (Object) this;
        List<Component> lines = new ArrayList<>();
        Tooltips.addLineage(stack, lines::add);
        Tooltips.addUsage(stack, lines::add);
        Tooltips.addToolKind(stack, lines::add);
        if (!lines.isEmpty() && !info.getReturnValue().isEmpty()) {
            info.getReturnValue().addAll(1, lines);
        }
    }
}
