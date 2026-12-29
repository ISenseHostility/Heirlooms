package tech.jarno.toolheirlooms.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import tech.jarno.toolheirlooms.heirloom.Bonuses;

@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class BlockStateBaseMixin {

    @Shadow
    protected abstract BlockState asState();

    /** The end result, so the bonus also counts for Efficiency and Haste. The player's own game asks this too. */
    @Inject(method = "getDestroyProgress", at = @At("RETURN"), cancellable = true)
    private void toolheirlooms$mineFaster(Player player, BlockGetter level, BlockPos pos, CallbackInfoReturnable<Float> info) {
        float speed = Bonuses.miningSpeed(player.getMainHandItem(), asState());
        if (speed != 1) {
            info.setReturnValue(info.getReturnValueF() * speed);
        }
    }
}
