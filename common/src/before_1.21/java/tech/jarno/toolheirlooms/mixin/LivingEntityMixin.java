package tech.jarno.toolheirlooms.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import tech.jarno.toolheirlooms.heirloom.ToolLife;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {

    /** Where the game itself is sure that the mob dies now. The weapon only loses durability after this. */
    @Inject(method = "die", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/damagesource/CombatTracker;recheckStatus()V"))
    private void toolheirlooms$rememberMob(DamageSource source, CallbackInfo info) {
        if (source.getDirectEntity() instanceof LivingEntity attacker) {
            ToolLife.onMobKilled((LivingEntity) (Object) this, source, attacker.getMainHandItem());
        }
    }
}
