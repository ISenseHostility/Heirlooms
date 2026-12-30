package tech.jarno.toolheirlooms.mixin;

import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import tech.jarno.toolheirlooms.compat.ItemData;

@Mixin(ItemStack.class)
abstract class ItemStackLoadMixin {

    /** Every item that is loaded from a world comes through here, also the ones in shulker boxes and bundles. */
    @Inject(method = "<init>(Lnet/minecraft/core/Holder;ILnet/minecraft/core/component/DataComponentPatch;)V", at = @At("RETURN"))
    private void toolheirlooms$findOldMemories(CallbackInfo info) {
        ItemData.findOldMemories((ItemStack) (Object) this);
    }
}
