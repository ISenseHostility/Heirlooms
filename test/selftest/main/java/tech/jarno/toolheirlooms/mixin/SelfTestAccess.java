package tech.jarno.toolheirlooms.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** What the self-test needs from the player. Only in the copy of the mod that servertest.py makes. */
@Mixin(LivingEntity.class)
public interface SelfTestAccess {

    @Invoker("detectEquipmentUpdates")
    void toolheirlooms$updateEquipment();

    @Accessor("attackStrengthTicker")
    void toolheirlooms$setAttackStrengthTicker(int ticks);
}
