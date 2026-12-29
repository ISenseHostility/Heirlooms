package tech.jarno.toolheirlooms.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import tech.jarno.toolheirlooms.heirloom.ToolLife;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {

    @Shadow
    public abstract ItemStack getItemBySlot(EquipmentSlot slot);

    /** Where the game itself is sure that the mob dies now. The weapon only loses durability after this. */
    @Inject(method = "die", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/damagesource/CombatTracker;recheckStatus()V"))
    private void toolheirlooms$rememberMob(DamageSource source, CallbackInfo info) {
        ToolLife.onMobKilled((LivingEntity) (Object) this, source, source.getWeaponItem());
    }

    /** The game only says which item it was. The tool itself is still in the slot, but there are zero of it now. */
    @Inject(method = "onEquippedItemBroken", at = @At("HEAD"))
    private void toolheirlooms$leaveKeepsake(Item item, EquipmentSlot slot, CallbackInfo info) {
        ItemStack gone = getItemBySlot(slot);
        if ((Object) this instanceof ServerPlayer player && gone != ItemStack.EMPTY && gone.getCount() == 0) {
            gone.setCount(1);
            ItemStack broken = gone.copy();
            gone.setCount(0);
            if (broken.is(item)) {
                ToolLife.onToolBroken(player, broken);
            }
        }
    }
}
