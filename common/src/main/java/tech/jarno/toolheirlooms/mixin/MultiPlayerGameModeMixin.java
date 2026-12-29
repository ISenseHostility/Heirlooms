package tech.jarno.toolheirlooms.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import tech.jarno.toolheirlooms.ModContent;

@Mixin(MultiPlayerGameMode.class)
abstract class MultiPlayerGameModeMixin {

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    private BlockPos destroyBlockPos;

    @Shadow
    private ItemStack destroyingItem;

    /**
     * The game starts a block over when the tool in your hand changes. The count of the block before arrives while you're
     * already mining the next one, and that isn't another tool.
     */
    @Inject(method = "sameDestroyTarget", at = @At("RETURN"), cancellable = true)
    private void toolheirlooms$ignoreUsage(BlockPos pos, CallbackInfoReturnable<Boolean> info) {
        if (!info.getReturnValueZ() && pos.equals(destroyBlockPos) && ItemStack.matchesIgnoringComponents(
                minecraft.player.getMainHandItem(), destroyingItem, type -> type == ModContent.USAGE)) {
            info.setReturnValue(true);
        }
    }
}
