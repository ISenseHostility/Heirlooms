package tech.jarno.toolheirlooms.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import tech.jarno.toolheirlooms.heirloom.ToolLife;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {

    /** Where the game itself is sure that the mob dies now. The weapon only loses durability after this. */
    @Inject(method = "die", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;handleKillingBlow()V"))
    private void toolheirlooms$rememberMob(DamageSource source, CallbackInfo info) {
        ToolLife.onMobKilled((LivingEntity) (Object) this, source, source.getWeaponItem());
    }

    @Inject(method = "onEquippedItemBroken", at = @At("HEAD"))
    private void toolheirlooms$leaveKeepsake(ItemStack broken, EquipmentSlot slot, CallbackInfo info) {
        if ((Object) this instanceof ServerPlayer player) {
            ToolLife.onToolBroken(player, broken);
        }
    }
}
