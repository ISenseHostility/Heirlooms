package tech.jarno.toolheirlooms.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import tech.jarno.toolheirlooms.heirloom.Bonuses;

@Mixin(Player.class)
abstract class PlayerMixin {

    /**
     * Works like Smite: less damage when the player attacks too early. The second number in this method is the extra damage
     * from enchantments, which is about to be multiplied with the attack strength.
     */
    @ModifyVariable(method = "attack", ordinal = 1, at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/world/entity/player/Player;getAttackStrengthScale(F)F"))
    private float toolheirlooms$hitHarder(float enchantments, Entity victim) {
        return enchantments + Bonuses.damage(((Player) (Object) this).getMainHandItem(), victim);
    }
}
