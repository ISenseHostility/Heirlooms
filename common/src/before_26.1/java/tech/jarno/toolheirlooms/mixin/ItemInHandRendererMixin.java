package tech.jarno.toolheirlooms.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import tech.jarno.toolheirlooms.compat.ItemData;

@Mixin(ItemInHandRenderer.class)
abstract class ItemInHandRendererMixin {

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    private ItemStack mainHandItem;

    /** Without this, the tool would bob down and up in the player's hand for every use, even if it didn't lose durability. */
    @Inject(method = "tick", at = @At("HEAD"))
    private void toolheirlooms$ignoreUsage(CallbackInfo info) {
        ItemStack held = minecraft.player.getMainHandItem();
        if (held != mainHandItem && ItemData.sameExceptUsage(held, mainHandItem)) {
            mainHandItem = held;
        }
    }
}
