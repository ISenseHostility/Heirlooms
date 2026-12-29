package tech.jarno.toolheirlooms.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import tech.jarno.toolheirlooms.heirloom.Bonuses;

@Mixin(EnchantmentHelper.class)
abstract class EnchantmentHelperMixin {

    /** Works like Smite: less damage when the player attacks too early, and it also counts for sweeps and spear charges. */
    @Inject(method = "modifyDamage", at = @At("RETURN"), cancellable = true)
    private static void toolheirlooms$hitHarder(ServerLevel level, ItemStack weapon, Entity victim, DamageSource source, float damage,
                                                CallbackInfoReturnable<Float> info) {
        float bonus = Bonuses.damage(weapon, victim);
        if (bonus != 0) {
            info.setReturnValue(info.getReturnValueF() + bonus);
        }
    }
}
